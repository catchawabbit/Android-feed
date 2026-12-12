package app.yourfeed.data

import android.content.Context
import android.provider.CallLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Call(val name: String, val number: String, val time: Long, val missed: Boolean, val outgoing: Boolean)

object CallsSource {
    /** The last few calls from the last two days. */
    suspend fun recent(context: Context, limit: Int = 3): List<Call> = withContext(Dispatchers.IO) {
        if (!Access.callLog(context)) return@withContext emptyList()
        val since = System.currentTimeMillis() - 2 * 24 * 3600_000L
        val calls = mutableListOf<Call>()
        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE),
                "${CallLog.Calls.DATE} > ?", arrayOf(since.toString()),
                "${CallLog.Calls.DATE} DESC",
            )?.use { c ->
                while (c.moveToNext() && calls.size < limit) {
                    val type = c.getInt(3)
                    val number = c.getString(1).orEmpty()
                    calls += Call(
                        name = c.getString(0)?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Unknown" },
                        number = number,
                        time = c.getLong(2),
                        missed = type == CallLog.Calls.MISSED_TYPE || type == CallLog.Calls.REJECTED_TYPE,
                        outgoing = type == CallLog.Calls.OUTGOING_TYPE,
                    )
                }
            }
        }
        calls
    }
}
