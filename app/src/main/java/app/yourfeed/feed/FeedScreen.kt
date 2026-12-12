package app.yourfeed.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import app.yourfeed.MainActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.data.Widgets
import app.yourfeed.ui.SectionHeader
import app.yourfeed.ui.TileGroup
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * The feed: every visible block in the user's order. Used both in the launcher overlay
 * and in the app's own screen.
 */
@Composable
fun FeedScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    header: LazyListScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val settings = remember { FeedSettings(context) }
    val order by settings.order.collectAsStateWithLifecycle(initialValue = FeedRegistry.ids)
    val hidden by settings.hidden.collectAsStateWithLifecycle(initialValue = emptySet())
    val blocks = order
        .filter { it !in hidden && FeedRegistry.unavailableReason(it) == null }
        .mapNotNull { FeedRegistry.find(it) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        header()
        items(blocks, key = { it.id }) { block ->
            when (block.id) {
                FeedRegistry.SEARCH -> SearchBar()
                FeedRegistry.AT_A_GLANCE -> AtAGlanceBlock()
                "weather" -> WeatherBlock()
                "media" -> MediaBlock()
                "next" -> UpNextBlock()
                "messages" -> MessagesBlock()
                "screen" -> ScreenTimeBlock()
                "photo" -> MemoriesBlock()
                "news" -> NewsBlock()
                "apps" -> AppsBlock()
                else -> {
                    val widgetId = Widgets.widgetId(block.id)
                    if (widgetId != null) WidgetBlock(widgetId) else PlaceholderBlock(block)
                }
            }
        }
        item(key = "footer") {
            Row(
                Modifier.fillMaxWidth().padding(top = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                FilledTonalButton(onClick = { MainActivity.open(context, MainActivity.SHOW_WIDGET_PICKER) }) {
                    Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Add widget", modifier = Modifier.padding(start = 8.dp))
                }
                FilledTonalButton(onClick = { MainActivity.open(context, MainActivity.SHOW_EDIT_FEED) }) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Edit feed", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun PlaceholderBlock(block: FeedBlock) {
    Column {
        SectionHeader(block.title)
        TileGroup(count = 1) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        block.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        block.source,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        if (block.stage <= 1) "Coming in the next build" else "Arrives in stage ${block.stage}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
