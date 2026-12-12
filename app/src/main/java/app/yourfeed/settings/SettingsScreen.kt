package app.yourfeed.settings

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.data.Access
import app.yourfeed.data.Apps
import app.yourfeed.data.FeedNotificationListener
import app.yourfeed.data.NewsSource
import app.yourfeed.data.Widgets
import app.yourfeed.feed.FeedData
import app.yourfeed.feed.FeedRegistry
import app.yourfeed.feed.FeedSettings
import app.yourfeed.ui.SectionHeader
import app.yourfeed.ui.TileGroup
import kotlinx.coroutines.launch

/** The app's own screen: what the feed may read, the feed's layout, news topics and look. */
@Composable
fun SettingsScreen(contentPadding: PaddingValues, onAddWidget: () -> Unit, editFeedRequest: Int = 0) {
    val context = LocalContext.current
    val settings = remember { FeedSettings(context) }
    val scope = rememberCoroutineScope()
    // Bumped whenever the user comes back from a system settings page, to re-check access.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        tick++
        FeedData.refresh(context)
    }

    val order by settings.order.collectAsStateWithLifecycle(initialValue = FeedRegistry.ids)
    val hidden by settings.hidden.collectAsStateWithLifecycle(initialValue = emptySet())
    val topics by settings.newsTopics.collectAsStateWithLifecycle(initialValue = NewsSource.defaultTopics)
    val dark by settings.darkTheme.collectAsStateWithLifecycle(initialValue = true)
    val widgetSizes by settings.widgetSizes.collectAsStateWithLifecycle(initialValue = emptyMap())

    val listState = rememberLazyListState()
    // Opened from the feed's Edit feed button: start at the Edit feed section.
    LaunchedEffect(editFeedRequest) {
        if (editFeedRequest > 0) listState.scrollToItem(EDIT_FEED_INDEX)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        item {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Your Feed", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Swipe right on your home screen to see it.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "access") { AccessGroup(tick) }

        item(key = "edit-header") {
            SectionHeader("Edit feed")
            Text(
                "Move sections up or down, or switch them off.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            )
        }
        item(key = "add-widget") {
            FilledTonalButton(onClick = onAddWidget, modifier = Modifier.padding(start = 8.dp, top = 12.dp)) {
                Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Add widget", modifier = Modifier.padding(start = 8.dp))
            }
        }

        item(key = "edit") {
            TileGroup(order.size) { i ->
                val id = order[i]
                val block = FeedRegistry.find(id) ?: return@TileGroup
                val unavailable = FeedRegistry.unavailableReason(id)
                val widgetId = Widgets.widgetId(id)
                Row(
                    Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(block.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(
                            if (widgetId != null) remember(widgetId) { Widgets.label(context, widgetId) } else block.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (id in hidden || unavailable != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        if (unavailable != null) {
                            Text(unavailable, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (widgetId != null) {
                            // Tap to cycle the widget's height.
                            val size = (widgetSizes[widgetId] ?: 1).coerceIn(0, 2)
                            Text(
                                "Size: " + listOf("Small", "Medium", "Large")[size] + " · tap to change",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { scope.launch { settings.setWidgetSize(widgetId, (size + 1) % 3) } },
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { settings.setOrder(order.move(i, i - 1)) } }, enabled = i > 0) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up")
                    }
                    IconButton(onClick = { scope.launch { settings.setOrder(order.move(i, i + 1)) } }, enabled = i < order.size - 1) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down")
                    }
                    if (widgetId != null) {
                        IconButton(onClick = {
                            scope.launch { settings.removeWidget(widgetId) }
                            Widgets.delete(context, widgetId)
                        }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove widget") }
                    } else {
                        Switch(
                            enabled = unavailable == null,
                            checked = id !in hidden && unavailable == null,
                            onCheckedChange = { on -> scope.launch { settings.setHidden(id, !on) } },
                            modifier = Modifier.padding(start = 4.dp, end = 8.dp),
                        )
                    }
                }
            }
        }

        item(key = "topics") {
            NewsTopics(topics) { updated -> scope.launch { settings.setNewsTopics(updated) } }
        }

        item(key = "look") {
            SectionHeader("Appearance")
            TileGroup(1) {
                Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Dark theme", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text("Colours follow your wallpaper", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = dark, onCheckedChange = { scope.launch { settings.setDarkTheme(it) } })
                }
            }
        }

        item(key = "launcher") { LauncherCard() }
    }
}

/** Position of the Edit feed header: after the title and the Access group. */
private const val EDIT_FEED_INDEX = 2

private fun List<String>.move(from: Int, to: Int): List<String> {
    if (to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

// --- Access ------------------------------------------------------------------------------------

private data class AccessItem(
    val icon: ImageVector,
    val title: String,
    val reason: String,
    val granted: Boolean,
    val request: () -> Unit,
)

@Composable
private fun AccessGroup(tick: Int) {
    val context = LocalContext.current
    val activity = context as Activity
    val prefs = remember { context.getSharedPreferences("asked", Context.MODE_PRIVATE) }
    var resultTick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        resultTick++
        FeedData.refresh(context, force = true)
    }

    /** Asks once; after a refusal Android stops showing the dialog, so the app's settings page opens instead. */
    fun ask(permission: String) {
        val askedBefore = prefs.getBoolean(permission, false)
        if (askedBefore && !activity.shouldShowRequestPermissionRationale(permission)) {
            openAppDetails(context)
        } else {
            prefs.edit().putBoolean(permission, true).apply()
            launcher.launch(permission)
        }
    }

    val items = remember(tick, resultTick) {
        listOf(
            AccessItem(Icons.Rounded.TouchApp, "Display over other apps", "Lets taps in the feed open apps, search and widgets", Settings.canDrawOverlays(context)) {
                Apps.start(context, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
            },
            AccessItem(Icons.Rounded.LocationOn, "Location", "Weather where you are, also when travelling", Access.location(context)) {
                ask(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            AccessItem(Icons.Rounded.Event, "Calendar", "Up next and At a glance", Access.calendar(context)) {
                ask(Manifest.permission.READ_CALENDAR)
            },
            if (Access.notificationsAvailable) {
                AccessItem(Icons.Rounded.Notifications, "Notification access", "Chat messages and music controls", Access.notifications(context)) {
                    openNotificationAccess(context)
                }
            } else {
                null
            },
            AccessItem(Icons.Rounded.Call, "Call history", "Recent and missed calls", Access.callLog(context)) {
                ask(Manifest.permission.READ_CALL_LOG)
            },
            AccessItem(Icons.Rounded.PhotoLibrary, "Photos", "On this day", Access.photos(context)) {
                ask(Manifest.permission.READ_MEDIA_IMAGES)
            },
            AccessItem(Icons.Rounded.Bluetooth, "Nearby devices", "Earbud and watch battery", Access.bluetooth(context)) {
                ask(Manifest.permission.BLUETOOTH_CONNECT)
            },
            AccessItem(Icons.Rounded.HourglassEmpty, "Usage access", "Screen time", Access.usage(context)) {
                Apps.start(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}")))
            },
        ).filterNotNull()
    }

    SectionHeader("Access")
    TileGroup(items.size) { i ->
        val item = items[i]
        Row(
            Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(item.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (item.granted) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Allowed", tint = MaterialTheme.colorScheme.primary)
            } else {
                FilledTonalButton(onClick = item.request) { Text("Allow") }
            }
        }
    }
    if (!Access.notificationsAvailable) {
        Text(
            "Chat messages and music controls are in Your Feed Full. Google blocks apps with notification " +
                "access when they're installed from a browser, so that version is installed differently.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
    } else if (!Access.notifications(context)) {
        Text(
            "If Android shows notification access as greyed out (\"restricted setting\"), open App info, " +
                "tap ⋮ at the top right, choose Allow restricted settings, then try again.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
        TextButton(onClick = { openAppDetails(context) }, modifier = Modifier.padding(start = 8.dp)) { Text("Open App info") }
    }
}

private fun openNotificationAccess(context: Context) {
    val component = ComponentName(context, FeedNotificationListener::class.java)
    val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
    if (!Apps.start(context, detail)) Apps.start(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

private fun openAppDetails(context: Context) {
    Apps.start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
}

// --- News topics -------------------------------------------------------------------------------

@Composable
private fun NewsTopics(topics: List<String>, onChange: (List<String>) -> Unit) {
    var draft by remember { mutableStateOf("") }
    fun add() {
        val t = draft.trim()
        if (t.isNotEmpty() && topics.none { it.equals(t, ignoreCase = true) }) onChange(topics + t)
        draft = ""
    }
    SectionHeader("News topics") {
        TextButton(onClick = { onChange(NewsSource.defaultTopics) }) { Text("Reset") }
    }
    TileGroup(topics.size + 1) { i ->
        if (i < topics.size) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(topics[i], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                IconButton(onClick = { onChange(topics - topics[i]) }) { Icon(Icons.Rounded.Close, contentDescription = "Remove ${topics[i]}") }
            }
        } else {
            Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Add a topic, team or person") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { add() }) { Icon(Icons.Rounded.Add, contentDescription = "Add topic") }
            }
        }
    }
}

// --- Launcher ----------------------------------------------------------------------------------

@Composable
private fun LauncherCard() {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Launcher setup", style = MaterialTheme.typography.titleMedium)
            Text(
                "1. Install Lawnchair and set it as your home app.\n" +
                    "2. In the app drawer search, type /lawnchairdebug, then turn on pref_ignoreFeedWhitelist in the debug menu.\n" +
                    "3. Home settings → Feed provider → Your Feed.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FilledTonalButton(onClick = { Apps.openUri(context, "https://github.com/LawnchairLauncher/lawnchair/releases") }) {
                Text("Get Lawnchair")
            }
        }
    }
}
