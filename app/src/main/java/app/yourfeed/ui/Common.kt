package app.yourfeed.ui

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.yourfeed.MainActivity
import app.yourfeed.data.Apps
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** An installed app's full-colour icon. Tapping it opens the app. Draws nothing if the app isn't installed. */
@Composable
fun AppIcon(pkg: String, size: Dp = 20.dp, modifier: Modifier = Modifier, clickable: Boolean = true) {
    val context = LocalContext.current
    val bitmap = rememberAppIcon(pkg) ?: return
    Image(
        bitmap,
        contentDescription = Apps.label(context, pkg),
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(if (clickable) Modifier.clickable { Apps.open(context, pkg) } else Modifier),
    )
}

@Composable
fun rememberAppIcon(pkg: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(pkg) {
        runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
}

/** Icons of the installed apps among [pkgs], for a section header. */
@Composable
fun AppIcons(pkgs: List<String>) {
    val context = LocalContext.current
    val installed = remember(pkgs) { pkgs.filter { Apps.isInstalled(context, it) } }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(end = 12.dp)) {
        installed.forEach { AppIcon(it, size = 22.dp) }
    }
}

private enum class Below { None, Drizzle, Rain, Fog }

/**
 * Weather symbol for a WMO code. Rain, drizzle and fog are a cloud with drops or mist lines
 * drawn under it, since the standard icon set has no clear symbols for them.
 */
@Composable
fun WeatherIcon(code: Int, isDay: Boolean = true, size: Dp = 24.dp, tint: Color = MaterialTheme.colorScheme.primary) {
    val (icon, below) = when (code) {
        0, 1 -> (if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay) to Below.None
        2 -> (if (isDay) Icons.Rounded.WbCloudy else Icons.Rounded.NightsStay) to Below.None
        3 -> Icons.Rounded.Cloud to Below.None
        45, 48 -> Icons.Rounded.Cloud to Below.Fog
        51, 53, 55, 56, 57 -> Icons.Rounded.Cloud to Below.Drizzle
        61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.Cloud to Below.Rain
        71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit to Below.None
        95, 96, 99 -> Icons.Rounded.FlashOn to Below.None
        else -> Icons.Rounded.Cloud to Below.None
    }
    if (below == Below.None) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size))
        return
    }
    Box(Modifier.size(size)) {
        // The cloud glyph sits in the top part; its bottom edge ends at about 67% of the box.
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.8f).align(Alignment.TopCenter))
        Canvas(Modifier.matchParentSize()) {
            val w = this.size.width
            val stroke = w * 0.08f
            when (below) {
                Below.Rain -> listOf(0.32f, 0.5f, 0.68f).forEach { x ->
                    drawLine(tint, Offset(w * x, w * 0.74f), Offset(w * (x - 0.07f), w * 0.95f), stroke, StrokeCap.Round)
                }
                Below.Drizzle -> listOf(0.36f, 0.64f).forEach { x ->
                    drawCircle(tint, radius = stroke * 0.8f, center = Offset(w * x, w * 0.84f))
                }
                Below.Fog -> {
                    drawLine(tint, Offset(w * 0.18f, w * 0.78f), Offset(w * 0.82f, w * 0.78f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.28f, w * 0.93f), Offset(w * 0.72f, w * 0.93f), stroke, StrokeCap.Round)
                }
                Below.None -> Unit
            }
        }
    }
}

fun timeFormatter(context: Context): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a")

/** "Today", "Tomorrow" or a weekday, for event times. */
fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.format(DateTimeFormatter.ofPattern("EEE d MMM"))
    }
}

/** "now", "5m", "3h", or a time/date for older items. */
fun ago(context: Context, millis: Long): String {
    val diff = System.currentTimeMillis() - millis
    val minutes = diff / 60_000
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 24 * 60 -> "${minutes / 60}h"
        else -> {
            val t: ZonedDateTime = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            if (minutes < 7 * 24 * 60) t.format(DateTimeFormatter.ofPattern("EEE")) else t.format(DateTimeFormatter.ofPattern("d MMM"))
        }
    }
}

fun minutesLabel(minutes: Int): String = when {
    minutes < 60 -> "${minutes}m"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

/** Opens the app's Settings screen, where the user grants access. */
fun openSettings(context: Context) {
    Apps.start(context, Intent(context, MainActivity::class.java))
}

/** One tile asking for access, shown in place of a section until it is allowed. */
@Composable
fun SetupTile(icon: ImageVector, title: String, text: String) {
    val context = LocalContext.current
    Row(
        Modifier.clickable { openSettings(context) }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Quiet one-line text tile for empty states. */
@Composable
fun QuietTile(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
    )
}
