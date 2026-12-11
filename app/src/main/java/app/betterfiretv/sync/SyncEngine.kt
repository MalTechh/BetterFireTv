package app.betterfiretv.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import app.betterfiretv.data.StateStore
import app.betterfiretv.data.SyncedState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class SyncMessage(val deviceId: String, val deviceName: String, val state: SyncedState)

data class Peer(val serviceName: String, val host: InetAddress, val port: Int, val name: String? = null, val lastSync: Long = 0, val error: String? = null)

/**
 * Local-first, serverless LAN sync. Each TV runs a tiny TCP endpoint advertised over mDNS
 * (`_bftv._tcp`). On any local change (debounced) or when a peer appears, TVs exchange
 * their full synced state; both sides merge deterministically (see data/Merge), so they
 * converge regardless of order. Idle cost: one blocked thread and an mDNS registration.
 */
@OptIn(FlowPreview::class)
class SyncEngine private constructor(private val context: Context) {
    private val store = StateStore.get(context)
    private val nsd = context.getSystemService(NsdManager::class.java)
    private var scope: CoroutineScope? = null
    private var server: ServerSocket? = null
    private var key: ByteArray? = null
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    private val peerMap = ConcurrentHashMap<String, Peer>()
    private val _peers = MutableStateFlow<List<Peer>>(emptyList())
    val peers: StateFlow<List<Peer>> = _peers
    val running = MutableStateFlow(false)

    private val myServiceName get() = "BFTV-" + store.deviceId.take(8)

    @Synchronized
    fun start() {
        val code = store.state.value.local.householdCode ?: return
        if (scope != null) return
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope = it }
        s.launch {
            key = Household.key(code)
            val ss = ServerSocket(0).also { server = it }
            running.value = true
            Log.i(TAG, "listening on port ${ss.localPort}")
            register(ss.localPort)
            discover()
            acceptLoop(ss)
        }
        store.syncedChanges.drop(1).debounce(2500).onEach { syncAll() }.launchIn(s)
    }

    @Synchronized
    fun stop() {
        val s = scope ?: return
        scope = null
        runCatching { regListener?.let(nsd::unregisterService) }
        runCatching { discListener?.let(nsd::stopServiceDiscovery) }
        regListener = null; discListener = null
        runCatching { server?.close() }
        server = null; key = null
        peerMap.clear(); publish()
        running.value = false
        s.cancel()
    }

    fun restart() { stop(); start() }

    fun syncAll(): Job? = scope?.launch { peerMap.values.toList().forEach { syncWith(it) } }

    // --- server --------------------------------------------------------------------------

    private fun acceptLoop(ss: ServerSocket) {
        while (!ss.isClosed) {
            val sock = runCatching { ss.accept() }.getOrNull() ?: break
            scope?.launch { runCatching { serve(sock) }.onFailure { Log.d(TAG, "serve: ${it.message}") } }
        }
    }

    private fun serve(sock: Socket) = sock.use {
        it.soTimeout = 8000
        val k = key ?: return
        val incoming = read(it, k)
        store.mergeRemote(incoming.state)
        write(it, k, message())
        notePeer(incoming)
    }

    // --- client --------------------------------------------------------------------------

    private fun syncWith(p: Peer) {
        val k = key ?: return
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(p.host, p.port), 3000)
                s.soTimeout = 8000
                write(s, k, message())
                val reply = read(s, k)
                store.mergeRemote(reply.state)
                peerMap[p.serviceName] = p.copy(name = reply.deviceName, lastSync = System.currentTimeMillis(), error = null)
            }
        } catch (e: Exception) {
            val why = if (e is javax.crypto.AEADBadTagException) "different household code" else e.javaClass.simpleName
            peerMap[p.serviceName] = p.copy(error = why)
        }
        publish()
    }

    private fun message() = SyncMessage(store.deviceId, store.state.value.local.deviceName, store.state.value.synced)

    private fun notePeer(m: SyncMessage) {
        peerMap.entries.firstOrNull { it.key == "BFTV-" + m.deviceId.take(8) }?.let { (k, v) ->
            peerMap[k] = v.copy(name = m.deviceName, lastSync = System.currentTimeMillis(), error = null)
            publish()
        }
    }

    private fun write(s: Socket, k: ByteArray, m: SyncMessage) {
        val body = Household.seal(k, StateStore.json.encodeToString(SyncMessage.serializer(), m).toByteArray())
        DataOutputStream(s.getOutputStream()).apply { writeInt(MAGIC); writeInt(body.size); write(body); flush() }
    }

    private fun read(s: Socket, k: ByteArray): SyncMessage {
        val inp = DataInputStream(s.getInputStream())
        require(inp.readInt() == MAGIC) { "not a BetterFireTV peer" }
        val n = inp.readInt()
        require(n in 1..MAX_BYTES) { "bad length" }
        val buf = ByteArray(n).also(inp::readFully)
        return StateStore.json.decodeFromString(SyncMessage.serializer(), String(Household.open(k, buf)))
    }

    // --- mDNS ----------------------------------------------------------------------------

    private fun register(port: Int) {
        val info = NsdServiceInfo().apply { serviceName = myServiceName; serviceType = TYPE; setPort(port) }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) { Log.w(TAG, "register failed $e") }
            override fun onServiceUnregistered(i: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) = Unit
        }
        regListener = l
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
    }

    private fun discover() {
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) = Unit
            override fun onDiscoveryStopped(t: String) = Unit
            override fun onStartDiscoveryFailed(t: String, e: Int) { Log.w(TAG, "discovery failed $e") }
            override fun onStopDiscoveryFailed(t: String, e: Int) = Unit
            override fun onServiceFound(i: NsdServiceInfo) {
                if (i.serviceName.startsWith("BFTV-") && i.serviceName != myServiceName) enqueueResolve(i)
            }
            override fun onServiceLost(i: NsdServiceInfo) { peerMap.remove(i.serviceName); publish() }
        }
        discListener = l
        nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, l)
    }

    // Older Android can only resolve one service at a time.
    @Synchronized
    private fun enqueueResolve(i: NsdServiceInfo) { resolveQueue.addLast(i); pumpResolve() }

    @Synchronized
    private fun pumpResolve() {
        if (resolving) return
        val next = resolveQueue.removeFirstOrNull() ?: return
        resolving = true
        @Suppress("DEPRECATION")
        nsd.resolveService(next, object : NsdManager.ResolveListener {
            override fun onResolveFailed(i: NsdServiceInfo, e: Int) = done()
            override fun onServiceResolved(i: NsdServiceInfo) {
                @Suppress("DEPRECATION") val host = i.host
                if (host != null) {
                    val p = Peer(i.serviceName, host, i.port)
                    peerMap[i.serviceName] = p
                    publish()
                    scope?.launch { syncWith(p) }
                }
                done()
            }
            private fun done() { synchronized(this@SyncEngine) { resolving = false }; pumpResolve() }
        })
    }

    private fun publish() { _peers.value = peerMap.values.sortedBy { it.serviceName } }

    companion object {
        private const val TAG = "BFTV/Sync"
        private const val TYPE = "_bftv._tcp."
        private const val MAGIC = 0x42465456 // "BFTV"
        private const val MAX_BYTES = 4 * 1024 * 1024

        @Volatile private var instance: SyncEngine? = null
        fun get(c: Context) = instance ?: synchronized(this) { instance ?: SyncEngine(c.applicationContext).also { instance = it } }
    }
}
