package app.yourfeed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * True when the feed is drawn over the blurred home screen (frosted glass).
 * Tiles then become translucent so the blur shows through.
 */
val LocalGlass = compositionLocalOf { false }

/** Tile fill: solid in the app, translucent over the frosted launcher background. */
@Composable
fun tileColor() = if (LocalGlass.current) {
    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.42f)
} else {
    MaterialTheme.colorScheme.surfaceContainer
}

private val Outer = 24.dp
private val Inner = 6.dp

/**
 * Grouped-list shape (Android 16 Settings style): large corners on the outside of a group,
 * small corners where two tiles meet.
 */
fun tileShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(Outer)
    index == 0 -> RoundedCornerShape(topStart = Outer, topEnd = Outer, bottomStart = Inner, bottomEnd = Inner)
    index == count - 1 -> RoundedCornerShape(topStart = Inner, topEnd = Inner, bottomStart = Outer, bottomEnd = Outer)
    else -> RoundedCornerShape(Inner)
}

/** A stack of tiles with 2 dp gaps between them. */
@Composable
fun TileGroup(
    count: Int,
    modifier: Modifier = Modifier,
    tile: @Composable (index: Int) -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(count) { index ->
            Surface(
                shape = tileShape(index, count),
                color = tileColor(),
                modifier = Modifier.fillMaxWidth(),
            ) { tile(index) }
        }
    }
}

/** Section title in the accent colour, with optional content on the right (app icons, actions). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}
