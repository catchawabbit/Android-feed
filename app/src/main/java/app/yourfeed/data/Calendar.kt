package app.yourfeed.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class CalendarEvent(
    val id: Long,
    val title: String,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val allDay: Boolean,
    val location: String,
    val calendarName: String,
    val color: Int,
) {
    fun openIntent(): Intent = Intent(Intent.ACTION_VIEW)
        .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id))
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start.toInstant().toEpochMilli())
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end.toInstant().toEpochMilli())
}

object CalendarSource {
    /** Events from every calendar on the phone that haven't ended yet, over the next [days] days. */
    suspend fun upcoming(context: Context, days: Long = 3, limit: Int = 8): List<CalendarEvent> =
        withContext(Dispatchers.IO) {
            if (!Access.calendar(context)) return@withContext emptyList()
            val now = System.currentTimeMillis()
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, now - 24 * 3600_000L) // all-day events are stored in UTC
            ContentUris.appendId(builder, now + days * 24 * 3600_000L)
            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
                CalendarContract.Instances.DISPLAY_COLOR,
                CalendarContract.Instances.SELF_ATTENDEE_STATUS,
            )
            val zone = ZoneId.systemDefault()
            val events = mutableListOf<CalendarEvent>()
            context.contentResolver.query(
                builder.build(), projection,
                "${CalendarContract.Instances.VISIBLE} = 1", null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(8) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    val allDay = c.getInt(4) == 1
                    // All-day events are stored as UTC midnights; read them back as local dates.
                    val start = if (allDay) {
                        Instant.ofEpochMilli(c.getLong(2)).atZone(ZoneId.of("UTC")).toLocalDate().atStartOfDay(zone)
                    } else {
                        Instant.ofEpochMilli(c.getLong(2)).atZone(zone)
                    }
                    val end = if (allDay) {
                        Instant.ofEpochMilli(c.getLong(3)).atZone(ZoneId.of("UTC")).toLocalDate().atStartOfDay(zone)
                    } else {
                        Instant.ofEpochMilli(c.getLong(3)).atZone(zone)
                    }
                    if (end.toInstant().toEpochMilli() <= now) continue
                    events += CalendarEvent(
                        id = c.getLong(0),
                        title = c.getString(1)?.takeIf { it.isNotBlank() } ?: "(No title)",
                        start = start,
                        end = end,
                        allDay = allDay,
                        location = c.getString(5).orEmpty(),
                        calendarName = c.getString(6).orEmpty(),
                        color = c.getInt(7),
                    )
                }
            }
            events.distinctBy { it.id to it.start }.take(limit)
        }
}
