package app.betterfiretv

import android.app.Application
import app.betterfiretv.data.StateStore
import app.betterfiretv.sync.SyncEngine

class BftvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        StateStore.get(this)
        SyncEngine.get(this).start() // no-op unless a household has been set up
    }
}
