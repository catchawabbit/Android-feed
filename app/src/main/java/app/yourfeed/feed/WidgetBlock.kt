package app.yourfeed.feed

import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.data.Widgets
import app.yourfeed.ui.tileColor

/** Heights for small, medium and large widgets. */
private val heights = listOf(120.dp, 200.dp, 320.dp)

/** A widget from another app, in a rounded tile like the feed's own sections. */
@Composable
fun WidgetBlock(widgetId: Int) {
    val context = LocalContext.current
    val settings = remember { FeedSettings(context) }
    val sizes by settings.widgetSizes.collectAsStateWithLifecycle(initialValue = emptyMap())
    val info = remember(widgetId) { Widgets.info(context, widgetId) } ?: return
    val height = heights[(sizes[widgetId] ?: 1).coerceIn(0, 2)]

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = tileColor(),
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
            val width = maxWidth
            AndroidView(
                factory = { c -> Widgets.createView(c, widgetId, info) },
                update = { view ->
                    // Tell the widget how much room it has, so it can pick its layout.
                    view.updateAppWidgetSize(Bundle(), listOf(SizeF(width.value, height.value)))
                },
                modifier = Modifier.fillMaxWidth().height(height),
            )
        }
    }
}

/** Shown at the top of the feed while taps can't open apps. */
@Composable
fun TapsBlockedBanner() {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.TouchApp, contentDescription = null)
            Column {
                Text("Taps can't open apps yet", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Open Your Feed from the app drawer and allow Display over other apps.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
