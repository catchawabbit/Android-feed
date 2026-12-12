package app.yourfeed.feed

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.data.Apps
import app.yourfeed.data.CalendarEvent
import app.yourfeed.data.DeviceBattery
import app.yourfeed.data.Pkg
import app.yourfeed.data.Status
import app.yourfeed.data.Weather
import app.yourfeed.ui.SectionHeader
import app.yourfeed.ui.TileGroup
import app.yourfeed.ui.minutesLabel
import app.yourfeed.ui.timeFormatter
import java.time.Duration
import java.time.ZonedDateTime

/** One thing that matters right now, with what tapping it does. */
private data class NowItem(val icon: ImageVector, val title: String, val text: String, val onTap: (Context) -> Unit)

/**
 * Right now: only what matters this moment, built from the phone's own data. The section is
 * absent when nothing qualifies, like Pixel's At a Glance. Travel, parcels and live games will
 * join it in later stages.
 */
@Composable
fun RightNowBlock() {
    val context = LocalContext.current
    val events by FeedData.events.collectAsStateWithLifecycle()
    val weather by FeedData.weather.collectAsStateWithLifecycle()
    val status by FeedData.status.collectAsStateWithLifecycle()
    val tick by FeedData.refreshes.collectAsStateWithLifecycle()
    val items = remember(events, weather, status, tick) { rightNow(context, events, weather, status) }
    if (items.isEmpty()) return

    Column {
        SectionHeader("Right now")
        TileGroup(items.size) { i ->
            val item = items[i]
            Row(
                Modifier.clickable { item.onTap(context) }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun rightNow(context: Context, events: List<CalendarEvent>, weather: Weather?, status: Status?): List<NowItem> {
    val now = ZonedDateTime.now()
    val time = timeFormatter(context)
    val items = mutableListOf<NowItem>()

    // A meeting that is on now or starts within the hour.
    events.firstOrNull { !it.allDay && it.end.isAfter(now) && it.start.isBefore(now.plusMinutes(60)) }?.let { e ->
        val where = e.location.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
        val minutes = Duration.between(now, e.start).toMinutes()
        val whenText = if (minutes <= 0) "On now · until ${e.end.format(time)}" else "Starts in $minutes min"
        items += NowItem(Icons.Rounded.Event, e.title, whenText + where) { Apps.start(it, e.openIntent()) }
    }

    // Rain on its way in the next few hours, while it isn't raining yet.
    if (weather != null && weather.code !in RAIN_CODES) {
        weather.hours.drop(1).take(3).firstOrNull { it.rainChance >= 60 }?.let { h ->
            items += NowItem(
                Icons.Rounded.Umbrella,
                "Rain likely around %02d:00".format(h.hour),
                "${h.rainChance}% chance · take an umbrella",
            ) { openWeather(it) }
        }
    }

    // Batteries running low.
    if (status != null && status.phoneBattery in 0..20 && !status.charging) {
        items += NowItem(Icons.Rounded.BatteryAlert, "Phone battery ${status.phoneBattery}%", "Charge soon") {
            Apps.start(it, Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
        }
    }
    status?.devices?.filter { it.level <= 20 && it.kind != DeviceBattery.Kind.Other }?.forEach { d ->
        items += NowItem(Icons.Rounded.Headphones, "${d.name} at ${d.level}%", "Charge them before you need them") {}
    }

    // Late evening: when the alarm goes off and how much sleep is left.
    val alarm = status?.nextAlarm
    if (alarm != null && (now.hour >= 21 || now.hour < 3)) {
        val left = Duration.between(now, alarm).toMinutes()
        if (left in 1..(12 * 60)) {
            items += NowItem(
                Icons.Rounded.NightsStay,
                "Alarm at ${alarm.format(time)}",
                "${minutesLabel(left.toInt())} of sleep if you go to bed now",
            ) { Apps.open(it, Pkg.CLOCK) }
        }
    }
    return items
}

private val RAIN_CODES = setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)
