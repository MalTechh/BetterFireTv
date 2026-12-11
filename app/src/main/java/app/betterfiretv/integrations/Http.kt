package app.betterfiretv.integrations

import java.net.HttpURLConnection
import java.net.URL

/** Minimal blocking HTTP helper (call from Dispatchers.IO). */
object Http {
    class Response(val code: Int, val body: String)

    fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        connectTimeout: Int = 4000,
        readTimeout: Int = 8000,
    ): Response {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = connectTimeout
            c.readTimeout = readTimeout
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) {
                c.doOutput = true
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return Response(code, text)
        } finally {
            c.disconnect()
        }
    }
}
