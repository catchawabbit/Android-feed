package app.yourfeed.data

import java.net.HttpURLConnection
import java.net.URL

object Http {
    /** Plain GET returning the body, or throwing on network errors and non-2xx answers. Call off the main thread. */
    fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "YourFeed/0.2 (personal Android feed)")
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code for $url")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
