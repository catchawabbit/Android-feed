package app.yourfeed.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlin.math.abs
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.MainActivity
import app.yourfeed.data.Widgets
import app.yourfeed.ui.SectionHeader
import app.yourfeed.ui.TileGroup
import app.yourfeed.ui.tileColor
import kotlinx.coroutines.launch

/**
 * The feed: every visible block in the user's order.
 *
 * Editing follows the Pixel home screen: long-press a block and it lifts with a small menu
 * (sizes for widgets, Remove, Edit feed, Add widget); keep holding and drag to move it.
 * Edit feed outlines every block with a bar to drag it by, Material's reorder pattern.
 */
@Composable
fun FeedScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    header: LazyListScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val settings = remember { FeedSettings(context) }
    val scope = rememberCoroutineScope()
    val order by settings.order.collectAsStateWithLifecycle(initialValue = FeedRegistry.ids)
    val hidden by settings.hidden.collectAsStateWithLifecycle(initialValue = emptySet())
    val sizes by settings.widgetSizes.collectAsStateWithLifecycle(initialValue = emptyMap())
    val shownIds = order.filter { it !in hidden && FeedRegistry.unavailableReason(it) == null }

    var editing by remember { mutableStateOf(false) }
    /** The block whose long-press menu is open. */
    var menuFor by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(listState.isScrollInProgress) { if (listState.isScrollInProgress) menuFor = null }

    // The order on screen lives here so dragging is instant; it is saved when a drag ends.
    val editList = remember { mutableStateListOf<String>() }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shownIds, editing) {
        if (draggingKey == null) {
            editList.clear()
            editList.addAll(shownIds)
        }
    }
    val latestOrder by rememberUpdatedState(order)

    fun startEditing() {
        menuFor = null
        editing = true
    }

    /** Puts the shown blocks, in their new order, back into the slots they hold in the full order. */
    fun saveOrder() {
        val full = latestOrder
        val shown = editList.toList()
        val shownSet = shown.toSet()
        val result = full.toMutableList()
        full.indices.filter { full[it] in shownSet }.forEachIndexed { i, slot -> result[slot] = shown[i] }
        scope.launch { settings.setOrder(result) }
    }

    fun moveDraggedIfNeeded() {
        val key = draggingKey ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.key == key } ?: return
        val center = current.offset + dragOffset + current.size / 2f
        val target = visible.firstOrNull {
            val k = it.key as? String
            k != null && k != key && k in editList && center > it.offset && center < it.offset + it.size
        } ?: return
        val from = editList.indexOf(key)
        val to = editList.indexOf(target.key as String)
        editList.add(to, editList.removeAt(from))
        // The dragged block's resting place moved by the other block's height; keep it under the finger.
        dragOffset += if (to > from) -target.size.toFloat() else target.size.toFloat()
    }

    fun remove(id: String) {
        menuFor = null
        editList.remove(id)
        val widgetId = Widgets.widgetId(id)
        if (widgetId != null) {
            scope.launch { settings.removeWidget(widgetId) }
            Widgets.delete(context, widgetId)
        } else {
            scope.launch { settings.setHidden(id, true) }
        }
    }

    val ids: List<String> = editList
    val density = androidx.compose.ui.platform.LocalDensity.current
    val barPx = with(density) { EDIT_BAR_HEIGHT.toPx() }
    val edgePx = with(density) { 96.dp.toPx() }

    LazyColumn(
        modifier = modifier.fillMaxSize().pointerInput(editing) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val item = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                    val k = it.key as? String
                    k != null && k in editList && down.position.y >= it.offset && down.position.y < it.offset + it.size
                }
                val key = item?.key as? String
                if (key != menuFor) menuFor = null
                if (item == null || key == null) return@awaitEachGesture
                val onBar = editing && down.position.y - item.offset < barPx

                // Decide whether this press becomes a drag: in Edit feed, by moving the bar;
                // otherwise by holding still for a long press first.
                val start: Boolean = when {
                    onBar -> {
                        var moved = false
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (abs(change.position.y - down.position.y) > viewConfiguration.touchSlop) {
                                moved = true
                                break
                            }
                        }
                        moved
                    }
                    editing -> false
                    else -> {
                        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            var gone = false
                            while (!gone) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                                gone = change == null || !change.pressed ||
                                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                            }
                            true
                        }
                        if (released == null) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuFor = key
                        }
                        released == null
                    }
                }
                if (!start) return@awaitEachGesture

                // From here the press belongs to the feed: nothing underneath gets a tap.
                var dragging = onBar
                if (dragging) {
                    draggingKey = key
                    dragOffset = 0f
                }
                var lastY = down.position.y
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val y = change.position.y
                    if (!dragging && abs(y - down.position.y) > viewConfiguration.touchSlop) {
                        dragging = true
                        menuFor = null
                        draggingKey = key
                        dragOffset = 0f
                    }
                    if (dragging) {
                        dragOffset += y - lastY
                        moveDraggedIfNeeded()
                        // Near the top or bottom edge the feed scrolls along.
                        val edge = when {
                            y < edgePx -> -24f
                            y > size.height - edgePx -> 24f
                            else -> 0f
                        }
                        if (edge != 0f) {
                            scope.launch {
                                val scrolled = listState.scrollBy(edge)
                                dragOffset += scrolled
                                moveDraggedIfNeeded()
                            }
                        }
                    }
                    lastY = y
                }
                if (dragging) {
                    draggingKey = null
                    dragOffset = 0f
                    saveOrder()
                }
            }
        },
        state = listState,
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        header()
        if (editing) {
            item(key = "edit-bar") {
                EditBar(
                    onAddWidget = { MainActivity.open(context, MainActivity.SHOW_WIDGET_PICKER) },
                    onDone = {
                        saveOrder()
                        editing = false
                    },
                )
            }
        }
        items(ids, key = { it }) { id ->
            val block = FeedRegistry.find(id) ?: return@items
            val isDragged = id == draggingKey
            val lifted = isDragged || id == menuFor
            val lift by animateFloatAsState(if (lifted) 1f else 0f, label = "lift")
            val widgetId = Widgets.widgetId(id)
            val itemModifier = Modifier
                .animateItem(placementSpec = if (isDragged) null else spring())
                .zIndex(if (lifted) 1f else 0f)
                .graphicsLayer {
                    // Lifted like a Pixel home screen item: slightly larger, following the finger.
                    val scale = 1f + 0.03f * lift
                    scaleX = scale
                    scaleY = scale
                    translationY = if (isDragged) dragOffset else 0f
                }
            if (editing) {
                EditFrame(
                    title = if (widgetId != null) remember(widgetId) { Widgets.label(context, widgetId) } else block.title,
                    note = if (id == FeedRegistry.RIGHT_NOW || id == "photo") "Shows up only when there's something" else null,
                    size = widgetId?.let { (sizes[it] ?: 1).coerceIn(0, 2) },
                    onSize = { s -> widgetId?.let { scope.launch { settings.setWidgetSize(it, s) } } },
                    onRemove = { remove(id) },
                    modifier = itemModifier,
                ) { BlockContent(block) }
            } else {
                Box(itemModifier) {
                    if (lift > 0f) {
                        // A soft highlight behind the lifted block.
                        Box(
                            Modifier.matchParentSize().graphicsLayer { alpha = lift }
                                .clip(RoundedCornerShape(28.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.35f)),
                        )
                    }
                    BlockContent(block)
                    if (id == menuFor) {
                        BlockMenu(
                            size = widgetId?.let { (sizes[it] ?: 1).coerceIn(0, 2) },
                            onSize = { s ->
                                menuFor = null
                                widgetId?.let { scope.launch { settings.setWidgetSize(it, s) } }
                            },
                            onRemove = { remove(id) },
                            onEdit = ::startEditing,
                            onAddWidget = {
                                menuFor = null
                                MainActivity.open(context, MainActivity.SHOW_WIDGET_PICKER)
                            },
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 4.dp),
                        )
                    }
                }
            }
        }
        if (editing) {
            // Sections the user removed can come back from here.
            val removed = order.filter { it in hidden && FeedRegistry.unavailableReason(it) == null }
            if (removed.isNotEmpty()) {
                item(key = "removed") {
                    Column {
                        SectionHeader("Removed sections")
                        TileGroup(removed.size) { i ->
                            val block = FeedRegistry.find(removed[i]) ?: return@TileGroup
                            Row(
                                Modifier.clickable { scope.launch { settings.setHidden(block.id, false) } }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Icon(block.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(block.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.Add, contentDescription = "Add ${block.title} back", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "footer") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                ) {
                    FilledTonalButton(onClick = { MainActivity.open(context, MainActivity.SHOW_WIDGET_PICKER) }) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Add widget", modifier = Modifier.padding(start = 8.dp))
                    }
                    FilledTonalButton(onClick = ::startEditing) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Edit", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockContent(block: FeedBlock) {
    when (block.id) {
        FeedRegistry.SEARCH -> SearchBar()
        FeedRegistry.AT_A_GLANCE -> AtAGlanceBlock()
        FeedRegistry.RIGHT_NOW -> RightNowBlock()
        "apps" -> AppsBlock()
        "weather" -> WeatherBlock()
        "media" -> MediaBlock()
        "next" -> UpNextBlock()
        "messages" -> MessagesBlock()
        "screen" -> ScreenTimeBlock()
        "photo" -> MemoriesBlock()
        else -> {
            val widgetId = Widgets.widgetId(block.id)
            if (widgetId != null) WidgetBlock(widgetId) else SectionHeader(block.title)
        }
    }
}

@Composable
private fun EditBar(onAddWidget: () -> Unit, onDone: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(onClick = onAddWidget) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Add widget", modifier = Modifier.padding(start = 8.dp))
        }
        Box(Modifier.weight(1f))
        Button(onClick = onDone) { Text("Done") }
    }
}

private val EDIT_BAR_HEIGHT = 68.dp

/**
 * A block in Edit feed: outlined, with a bar on top to drag it by and its controls. The block
 * itself doesn't react to taps while editing.
 */
@Composable
private fun EditFrame(
    title: String,
    note: String?,
    size: Int?,
    onSize: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .padding(top = 12.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp))
            .padding(6.dp),
    ) {
        Surface(shape = CircleShape, color = tileColor(), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.DragHandle, contentDescription = "Drag to move", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                if (size != null) SizePicker(size, onSize)
                FilledIconButton(
                    onClick = onRemove,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier.size(36.dp),
                ) { Icon(Icons.Rounded.Remove, contentDescription = "Remove") }
            }
        }
        Box {
            content()
            Box(Modifier.matchParentSize().swallowTaps())
        }
    }
}

/** Small / medium / large as three round buttons, the current one filled. */
@Composable
private fun SizePicker(size: Int, onSize: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("S", "M", "L").forEachIndexed { i, label ->
            val selected = i == size
            Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onSize(i) },
            ) {
                Box(contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

/** The long-press menu, in the style of the Pixel home screen's: a small card of actions. */
@Composable
private fun BlockMenu(
    size: Int?,
    onSize: (Int) -> Unit,
    onRemove: () -> Unit,
    onEdit: () -> Unit,
    onAddWidget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        modifier = modifier.width(220.dp),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            if (size != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Size", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    SizePicker(size, onSize)
                }
            }
            MenuRow(Icons.Rounded.Remove, "Remove", onRemove)
            MenuRow(Icons.Rounded.Edit, "Edit feed", onEdit)
            MenuRow(Icons.Rounded.Widgets, "Add widget", onAddWidget)
        }
    }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Lets presses and drags through (so the feed scrolls) but consumes every finger lift, which
 * buttons and widgets underneath then treat as a cancelled tap.
 */
private fun Modifier.swallowTaps(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { if (it.changedToUpIgnoreConsumed()) it.consume() }
            if (event.changes.none { it.pressed }) break
        }
    }
}
