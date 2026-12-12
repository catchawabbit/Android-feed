package app.yourfeed.settings

import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.yourfeed.data.Apps
import app.yourfeed.data.Widgets
import app.yourfeed.ui.AppIcon
import app.yourfeed.ui.SectionHeader
import app.yourfeed.ui.TileGroup

/** Every widget on the phone, grouped by app, with previews. */
@Composable
fun WidgetPicker(contentPadding: PaddingValues, onPick: (AppWidgetProviderInfo) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    val byApp = remember { Widgets.available(context).groupBy { it.provider.packageName } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text("Add a widget", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        items(byApp.entries.toList(), key = { it.key }) { (pkg, widgets) ->
            Column {
                SectionHeader(Apps.label(context, pkg)) { AppIcon(pkg, size = 22.dp, clickable = false, modifier = Modifier.padding(end = 12.dp)) }
                TileGroup(widgets.size) { i -> WidgetOption(widgets[i]) { onPick(widgets[i]) } }
            }
        }
    }
}

@Composable
private fun WidgetOption(info: AppWidgetProviderInfo, onClick: () -> Unit) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.densityDpi
    val preview = remember(info.provider) {
        runCatching {
            (info.loadPreviewImage(context, density) ?: info.loadIcon(context, density))
                ?.let { d ->
                    val w = d.intrinsicWidth.coerceIn(1, 720)
                    val h = d.intrinsicHeight.coerceIn(1, 720)
                    d.toBitmap(w, h).asImageBitmap()
                }
        }.getOrNull()
    }
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (preview != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(
                    preview,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.heightIn(max = 160.dp).clip(RoundedCornerShape(16.dp)),
                )
            }
        }
        Text(info.loadLabel(context.packageManager), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        val cells = "${info.targetCellWidth.takeIf { it > 0 } ?: "–"} × ${info.targetCellHeight.takeIf { it > 0 } ?: "–"}"
        if (info.targetCellWidth > 0) {
            Text(cells, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
