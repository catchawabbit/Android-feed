package app.yourfeed.feed

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.data.Access
import app.yourfeed.data.Apps
import app.yourfeed.data.CalendarEvent
import app.yourfeed.data.DeviceBattery
import app.yourfeed.data.MediaSource
import app.yourfeed.data.NowPlaying
import app.yourfeed.data.Pkg
import app.yourfeed.ui.AppIcon
import app.yourfeed.ui.AppIcons
import app.yourfeed.ui.QuietTile
import app.yourfeed.ui.SectionHeader
import app.yourfeed.ui.SetupTile
import app.yourfeed.ui.TileGroup
import app.yourfeed.ui.ago
import app.yourfeed.ui.dayLabel
import app.yourfeed.ui.minutesLabel
import app.yourfeed.ui.tileColor
import app.yourfeed.ui.timeFormatter
import app.yourfeed.ui.WeatherIcon
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Re-checks an access rule each time the feed refreshes (after the user may have changed it). */
@Composable
private fun rememberAccess(check: (Context) -> Boolean): Boolean {
    val context = LocalContext.current
    val tick by FeedData.refreshes.collectAsStateWithLifecycle()
    return remember(tick) { check(context) }
}

// --- At a glance -------------------------------------------------------------------------------

@Composable
fun AtAGlanceBlock() {
    val context = LocalContext.current
    val weather by FeedData.weather.collectAsStateWithLifecycle()
    val events by FeedData.events.collectAsStateWithLifecycle()
    val status by FeedData.status.collectAsStateWithLifecycle()
    val tick by FeedData.refreshes.collectAsStateWithLifecycle()
    val now = remember(tick) { LocalDateTime.now() }
    val greeting = when (now.hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    // The next timed event today, or the next one at all.
    val next = events.firstOrNull { !it.allDay } ?: events.firstOrNull()

    Column(
        Modifier.padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            now.format(DateTimeFormatter.ofPattern("EEE, MMM d")),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            weather?.let { w ->
                WeatherIcon(w.code, w.isDay, size = 20.dp)
                Text("${w.temp}° · ${w.description}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            } ?: Text(greeting, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (next != null) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { Apps.start(context, next.openIntent()) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(
                    "${next.title} · ${eventWhen(context, next, short = true)}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        status?.let { s ->
            Row(
                Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                s.nextAlarm?.takeIf { it.isBefore(ZonedDateTime.now().plusHours(24)) }?.let { alarm ->
                    Chip(Icons.Rounded.Alarm, alarm.format(timeFormatter(context))) { Apps.open(context, Pkg.CLOCK) }
                }
                if (s.phoneBattery >= 0) {
                    Chip(
                        if (s.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                        "Phone ${s.phoneBattery}%",
                    )
                }
                s.devices.forEach { d ->
                    val icon = when (d.kind) {
                        DeviceBattery.Kind.Earbuds -> Icons.Rounded.Headphones
                        DeviceBattery.Kind.Watch -> Icons.Rounded.Watch
                        DeviceBattery.Kind.Other -> Icons.Rounded.Bluetooth
                    }
                    Chip(icon, "${d.name} ${d.level}%")
                }
            }
        }
    }
}

@Composable
private fun Chip(icon: ImageVector, label: String, onClick: (() -> Unit)? = null) {
    Surface(
        shape = CircleShape,
        color = tileColor(),
        modifier = if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun eventWhen(context: Context, e: CalendarEvent, short: Boolean = false): String {
    val time = timeFormatter(context)
    val now = ZonedDateTime.now()
    if (e.allDay) return if (short) dayLabel(e.start.toLocalDate()) else "${dayLabel(e.start.toLocalDate())} · All day"
    if (!e.start.isAfter(now)) return "Now · until ${e.end.format(time)}"
    val minutes = java.time.Duration.between(now, e.start).toMinutes()
    if (minutes < 60) return "In $minutes min"
    val day = dayLabel(e.start.toLocalDate())
    return if (short) "$day ${e.start.format(time)}" else "$day · ${e.start.format(time)}–${e.end.format(time)}"
}

// --- Weather -----------------------------------------------------------------------------------

@Composable
fun WeatherBlock() {
    val context = LocalContext.current
    val weather by FeedData.weather.collectAsStateWithLifecycle()
    val hasLocation = rememberAccess(Access::location)
    Column {
        SectionHeader("Weather" + (weather?.place?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
        val w = weather
        if (w == null) {
            TileGroup(1) {
                if (!hasLocation) {
                    SetupTile(Icons.Rounded.LocationOn, "Allow location", "Weather follows you when you travel")
                } else {
                    QuietTile("Getting the weather…")
                }
            }
            return@Column
        }
        TileGroup(2) { index ->
            if (index == 0) {
                Row(
                    Modifier
                        .clickable { openWeather(context) }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${w.temp}°", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "${w.description} · Feels ${w.feelsLike}°",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "H ${w.high}° · L ${w.low}°" + if (w.rainChance >= 30) " · Rain ${w.rainChance}% later" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    WeatherIcon(w.code, w.isDay, size = 56.dp)
                }
            } else {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        w.hours.forEach { h -> ForecastCell(h.label, h.code, h.isDay, "${h.temp}°") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        w.days.forEach { d -> ForecastCell(d.label, d.code, true, "${d.high}°", "${d.low}°") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastCell(label: String, code: Int, isDay: Boolean, value: String, low: String? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        WeatherIcon(code, isDay, size = 22.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            // The low is dimmed so "5° 0°" reads as high and low, as in Pixel Weather.
            if (low != null) Text(low, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }
}

/** Pixel's weather lives in the Google app; fall back to a web search. */
private fun openWeather(context: Context) {
    if (!Apps.openUri(context, "dynact://velour/weather/ProxyActivity")) {
        Apps.openUri(context, "https://www.google.com/search?q=weather")
    }
}

// --- Now playing -------------------------------------------------------------------------------

@Composable
fun MediaBlock() {
    val context = LocalContext.current
    val playing by FeedData.nowPlaying.collectAsStateWithLifecycle()
    val hasAccess = rememberAccess(Access::notifications)
    Column {
        SectionHeader("Now playing") { AppIcons(listOf(playing?.pkg ?: Pkg.YT_MUSIC)) }
        TileGroup(1) {
            val p = playing
            when {
                !hasAccess && Access.notificationsAvailable ->
                    SetupTile(Icons.Rounded.MusicNote, "Allow notification access", "Shows and controls what's playing")
                p == null -> Row(
                    Modifier.clickable { Apps.open(context, Pkg.YT_MUSIC) }.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(if (hasAccess) "Nothing playing · Open YouTube Music" else "Open YouTube Music", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> Player(p)
            }
        }
    }
}

@Composable
private fun Player(p: NowPlaying) {
    val context = LocalContext.current
    var position by remember(p) { mutableLongStateOf(p.positionNow()) }
    LaunchedEffect(p) {
        while (p.playing) {
            position = p.positionNow()
            delay(500)
        }
    }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable { MediaSource.open(context) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val art = remember(p.art) { p.art?.asImageBitmap() }
            if (art != null) {
                Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
            } else {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            }
            Column(Modifier.weight(1f)) {
                Text(p.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (p.durationMs > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { (position.toFloat() / p.durationMs).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(clock(position), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(clock(p.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { MediaSource.previous() }) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous") }
            FilledIconButton(
                onClick = { MediaSource.playPause() },
                modifier = Modifier.size(56.dp),
                colors = IconButtonDefaults.filledIconButtonColors(),
            ) {
                Icon(if (p.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (p.playing) "Pause" else "Play")
            }
            IconButton(onClick = { MediaSource.next() }) { Icon(Icons.Rounded.SkipNext, contentDescription = "Next") }
        }
    }
}

private fun clock(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

// --- Up next -----------------------------------------------------------------------------------

@Composable
fun UpNextBlock() {
    val context = LocalContext.current
    val events by FeedData.events.collectAsStateWithLifecycle()
    val hasAccess = rememberAccess(Access::calendar)
    Column {
        SectionHeader("Up next") { AppIcons(listOf(Pkg.CALENDAR)) }
        when {
            !hasAccess -> TileGroup(1) { SetupTile(Icons.Rounded.Event, "Allow calendar access", "Shows events from all your calendars") }
            events.isEmpty() -> TileGroup(1) { QuietTile("Nothing in the next 3 days") }
            else -> {
                val shown = events.take(4)
                TileGroup(shown.size) { i ->
                    val e = shown[i]
                    Row(
                        Modifier.clickable { Apps.start(context, e.openIntent()) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.width(4.dp).height(36.dp).clip(CircleShape).background(Color(e.color or 0xFF000000.toInt())))
                        Column(Modifier.weight(1f)) {
                            Text(e.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val where = e.location.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                            Text(
                                eventWhen(context, e) + where,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Messages & calls --------------------------------------------------------------------------

@Composable
fun MessagesBlock() {
    val context = LocalContext.current
    val messages by FeedData.messages.collectAsStateWithLifecycle()
    val calls by FeedData.calls.collectAsStateWithLifecycle()
    val hasNotifications = rememberAccess(Access::notifications)
    Column {
        SectionHeader("Messages & calls") {
            AppIcons(listOf(Pkg.MESSAGES, Pkg.WHATSAPP, Pkg.TELEGRAM, Pkg.SIGNAL, Pkg.DIALER))
        }
        val shownMessages = messages.take(4)
        val shownCalls = calls.take(2)
        // The standard version has no notification access, so it shows calls only and asks for nothing.
        val setupRows = if (!hasNotifications && Access.notificationsAvailable) 1 else 0
        val messageRows = if (hasNotifications) shownMessages.size else setupRows
        val count = messageRows + shownCalls.size
        if (count == 0) {
            TileGroup(1) { QuietTile("You're all caught up") }
            return@Column
        }
        TileGroup(count) { i ->
            when {
                setupRows == 1 && i == 0 ->
                    SetupTile(Icons.Rounded.Chat, "Allow notification access", "Shows unread WhatsApp, Telegram, Signal and SMS")
                hasNotifications && i < shownMessages.size -> {
                    val m = shownMessages[i]
                    Row(
                        Modifier.clickable { Apps.send(m.contentIntent, context, m.pkg) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box {
                            val avatar = remember(m.avatar) { m.avatar?.asImageBitmap() }
                            if (avatar != null) {
                                Image(avatar, contentDescription = null, modifier = Modifier.size(40.dp).clip(CircleShape))
                            } else {
                                AppIcon(m.pkg, size = 40.dp, clickable = false)
                            }
                            if (avatar != null) {
                                AppIcon(m.pkg, size = 16.dp, clickable = false, modifier = Modifier.align(Alignment.BottomEnd))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(m.sender, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(m.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ago(context, m.time), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (m.count > 1) {
                                Box(
                                    Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 7.dp, vertical = 1.dp),
                                ) { Text("${m.count}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary) }
                            }
                        }
                    }
                }
                else -> {
                    val c = shownCalls[i - messageRows]
                    Row(
                        Modifier.clickable { Apps.open(context, Pkg.DIALER) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val color = if (c.missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        Box(Modifier.size(40.dp).clip(CircleShape).background(tileColor()), contentAlignment = Alignment.Center) {
                            Icon(
                                when {
                                    c.missed -> Icons.Rounded.CallMissed
                                    c.outgoing -> Icons.Rounded.CallMade
                                    else -> Icons.Rounded.CallReceived
                                },
                                contentDescription = null,
                                tint = color,
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            Text(
                                if (c.missed) "Missed call" else if (c.outgoing) "Outgoing call" else "Incoming call",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (c.missed) color else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(ago(context, c.time), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// --- Screen time -------------------------------------------------------------------------------

@Composable
fun ScreenTimeBlock() {
    val context = LocalContext.current
    val usage by FeedData.screenTime.collectAsStateWithLifecycle()
    val hasAccess = rememberAccess(Access::usage)
    Column {
        SectionHeader("Screen time") { AppIcons(listOf(Pkg.WELLBEING)) }
        val u = usage
        TileGroup(1) {
            when {
                !hasAccess -> SetupTile(Icons.Rounded.HourglassEmpty, "Allow usage access", "Shows today's screen time and top apps")
                u == null -> QuietTile("Counting…")
                else -> Column(
                    Modifier.clickable { Apps.open(context, Pkg.WELLBEING) }.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(minutesLabel(u.totalMinutes), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.weight(1f))
                        Text("${u.unlocks} unlocks", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (u.yesterdayMinutes > 0) {
                        val diff = u.totalMinutes - u.yesterdayMinutes
                        Text(
                            "${minutesLabel(kotlin.math.abs(diff))} ${if (diff >= 0) "more" else "less"} than all of yesterday",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val max = (u.top.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)
                    u.top.forEach { app ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppIcon(app.pkg, size = 28.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row {
                                    Text(app.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 1)
                                    Text(minutesLabel(app.minutes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Box(
                                    Modifier.fillMaxWidth(app.minutes.toFloat() / max).height(4.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- On this day -------------------------------------------------------------------------------

@Composable
fun MemoriesBlock() {
    val context = LocalContext.current
    val memories by FeedData.memories.collectAsStateWithLifecycle()
    val hasAccess = rememberAccess(Access::photos)
    // No photos from this date in earlier years: the section stays out of the way.
    if (hasAccess && memories.isEmpty()) return
    Column {
        SectionHeader("On this day") { AppIcons(listOf(Pkg.PHOTOS)) }
        TileGroup(1) {
            if (!hasAccess) {
                SetupTile(Icons.Rounded.PhotoLibrary, "Allow photo access", "Shows photos from this day in past years")
            } else {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    memories.forEach { m ->
                        val image = remember(m.uri) { m.thumbnail.asImageBitmap() }
                        Box(
                            Modifier.size(132.dp).clip(RoundedCornerShape(16.dp)).clickable {
                                Apps.start(
                                    context,
                                    android.content.Intent(android.content.Intent.ACTION_VIEW)
                                        .setDataAndType(m.uri, "image/*")
                                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                )
                            },
                        ) {
                            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(132.dp))
                            Text(
                                if (m.yearsAgo == 1) "1 year ago" else "${m.yearsAgo} years ago",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- News --------------------------------------------------------------------------------------

@Composable
fun NewsBlock() {
    val context = LocalContext.current
    val news by FeedData.news.collectAsStateWithLifecycle()
    val loading by FeedData.loadingNetwork.collectAsStateWithLifecycle()
    Column {
        SectionHeader("News") { AppIcons(listOf(Pkg.GOOGLE_NEWS)) }
        if (news.isEmpty()) {
            TileGroup(1) { QuietTile(if (loading) "Getting headlines…" else "No headlines right now") }
            return@Column
        }
        val shown = news.take(8)
        TileGroup(shown.size) { i ->
            val n = shown[i]
            Row(
                Modifier.clickable { Apps.openUri(context, n.link) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(n.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(n.source, n.topic, if (n.time > 0) ago(context, n.time) else "").filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// --- Apps --------------------------------------------------------------------------------------

@Composable
fun AppsBlock() {
    val apps by FeedData.apps.collectAsStateWithLifecycle()
    val hasAccess = rememberAccess(Access::usage)
    Column {
        SectionHeader("Apps")
        val a = apps
        when {
            !hasAccess -> TileGroup(1) { SetupTile(Icons.Rounded.HourglassEmpty, "Allow usage access", "Shows your suggested and recent apps") }
            a == null -> TileGroup(1) { QuietTile("Loading apps…") }
            else -> {
                val rows = buildList {
                    if (a.suggested.isNotEmpty()) add("Suggested" to a.suggested)
                    if (a.recent.isNotEmpty()) add("Recent" to a.recent)
                }
                if (rows.isEmpty()) {
                    TileGroup(1) { QuietTile("No recent apps yet") }
                    return@Column
                }
                TileGroup(rows.size) { i ->
                    val (title, pkgs) = rows[i]
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                        pkgs.chunked(4).forEach { line ->
                            Row(Modifier.fillMaxWidth()) {
                                line.forEach { AppTile(it, Modifier.weight(1f)) }
                                repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTile(pkg: String, modifier: Modifier) {
    val context = LocalContext.current
    val label = remember(pkg) { Apps.label(context, pkg) }
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable { Apps.open(context, pkg) }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppIcon(pkg, size = 52.dp, clickable = false)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
