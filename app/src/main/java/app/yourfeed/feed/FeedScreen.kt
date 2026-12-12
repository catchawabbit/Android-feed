package app.yourfeed.feed

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
 * Long-pressing any block enters edit mode, as on iOS: blocks wobble, each gets a bar to drag it
 * by, a − to remove it and, for widgets, small/medium/large. Done saves and leaves edit mode.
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
    val listState = rememberLazyListState()

    // While editing, the order lives here so dragging is instant; it is saved when a drag ends.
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
        if (!editing) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
        editList.remove(id)
        val widgetId = Widgets.widgetId(id)
        if (widgetId != null) {
            scope.launch { settings.removeWidget(widgetId) }
            Widgets.delete(context, widgetId)
        } else {
            scope.launch { settings.setHidden(id, true) }
        }
    }

    val ids: List<String> = if (editing) editList else shownIds

    LazyColumn(
        modifier = modifier.fillMaxSize(),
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
            val itemModifier = Modifier
                .animateItem(placementSpec = if (isDragged) null else spring())
                .then(
                    if (isDragged) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset }
                    } else {
                        Modifier
                    },
                )
            if (editing) {
                val widgetId = Widgets.widgetId(id)
                EditFrame(
                    title = if (widgetId != null) remember(widgetId) { Widgets.label(context, widgetId) } else block.title,
                    note = if (id == FeedRegistry.RIGHT_NOW || id == "photo") "Shows up only when there's something" else null,
                    seed = id.hashCode(),
                    size = widgetId?.let { (sizes[it] ?: 1).coerceIn(0, 2) },
                    onSize = { s -> widgetId?.let { scope.launch { settings.setWidgetSize(it, s) } } },
                    onRemove = { remove(id) },
                    dragHandle = Modifier.pointerInput(id) {
                        detectDragGestures(
                            onDragStart = {
                                draggingKey = id
                                dragOffset = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.y
                                moveDraggedIfNeeded()
                            },
                            onDragEnd = {
                                draggingKey = null
                                dragOffset = 0f
                                saveOrder()
                            },
                            onDragCancel = {
                                draggingKey = null
                                dragOffset = 0f
                            },
                        )
                    },
                    modifier = itemModifier,
                ) { BlockContent(block) }
            } else {
                Box(itemModifier.longPressAnywhere(::startEditing)) { BlockContent(block) }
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

/** A block in edit mode: a bar to drag it by, its controls, and the block itself, wobbling and not tappable. */
@Composable
private fun EditFrame(
    title: String,
    note: String?,
    seed: Int,
    size: Int?,
    onSize: (Int) -> Unit,
    onRemove: () -> Unit,
    dragHandle: Modifier,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val wobble = rememberInfiniteTransition(label = "wobble")
    val angle by wobble.animateFloat(
        initialValue = -0.35f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 150 + (seed and 0x3F)), RepeatMode.Reverse),
        label = "angle",
    )
    Column(modifier.padding(top = 12.dp)) {
        Surface(shape = CircleShape, color = tileColor(), modifier = Modifier.fillMaxWidth().then(dragHandle)) {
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
                if (size != null) {
                    listOf("S", "M", "L").forEachIndexed { i, label ->
                        val selected = i == size
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onSize(i) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelLarge) }
                            }
                        }
                    }
                }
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
        Box(Modifier.graphicsLayer { rotationZ = angle }) {
            content()
            // While editing, the block itself doesn't react to taps (scrolling the feed still works).
            Box(Modifier.matchParentSize().swallowTaps())
        }
    }
}

/** Long press anywhere on the block, even over buttons and widgets; the press then goes nowhere else. */
private fun Modifier.longPressAnywhere(onLongPress: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                if (!change.pressed) return@withTimeoutOrNull true
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull true
            }
            @Suppress("UNREACHABLE_CODE")
            true
        }
        if (released == null) {
            onLongPress()
            // Swallow the rest of this press so the block underneath doesn't also get a tap.
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
                if (event.changes.none { it.pressed }) break
            }
        }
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
