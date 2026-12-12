package app.yourfeed.search

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.feed.FeedData
import app.yourfeed.feed.FeedSettings
import app.yourfeed.ui.LocalGlass
import app.yourfeed.ui.SectionHeader
import app.yourfeed.ui.TileGroup
import app.yourfeed.ui.YourFeedTheme
import app.yourfeed.ui.rememberAppIcon
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Search from the feed, as on the Pixel home screen: apps first, then Settings pages, then the
 * web. Enter opens the top result. Whatever it opens, this screen closes, so Back from there
 * lands in the feed.
 */
class SearchActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings = remember { FeedSettings(this) }
            val dark by settings.darkTheme.collectAsStateWithLifecycle(initialValue = true)
            YourFeedTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalGlass provides true) {
                    SearchScreen(onOpen = ::openAndClose, onClose = ::finish)
                }
            }
        }
    }

    /** Opens the first intent something handles, then closes search. */
    private fun openAndClose(intents: List<Intent>) {
        for (intent in intents) {
            try {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                finish()
                return
            } catch (e: RuntimeException) {
                Log.w("YourFeedSearch", "Could not open $intent", e)
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        overridePendingTransition(0, android.R.anim.fade_out)
    }
}

@Composable
private fun SearchScreen(onOpen: (List<Intent>) -> Unit, onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var settingPages by remember { mutableStateOf<List<SettingEntry>>(emptyList()) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            apps = SearchSources.apps(context)
            settingPages = SearchSources.settings(context)
        }
    }
    val recent by FeedData.apps.collectAsStateWithLifecycle()

    val appMatches = remember(query, apps) { SearchSources.matchApps(apps, query).take(10) }
    val settingMatches = remember(query, settingPages) { SearchSources.matchSettings(settingPages, query).take(4) }
    val website = remember(query) { SearchSources.asWebsite(query) }
    val q = query.trim()

    fun openTop() {
        when {
            q.isEmpty() -> Unit
            website != null -> onOpen(listOf(Intent(Intent.ACTION_VIEW, website)))
            appMatches.isNotEmpty() -> onOpen(listOf(appMatches.first().intent))
            else -> onOpen(SearchSources.webSearch(q))
        }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(56.dp),
        ) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Search apps, settings and web", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { openTop() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (q.isEmpty()) {
                val pkgs = recent?.recent.orEmpty().take(5)
                if (pkgs.isNotEmpty()) {
                    item(key = "recent") {
                        Column {
                            SectionHeader("Recent apps")
                            TileGroup(1) {
                                AppRow(pkgs.mapNotNull { p -> apps.firstOrNull { it.pkg == p } }) { onOpen(listOf(it.intent)) }
                            }
                        }
                    }
                }
                return@LazyColumn
            }
            if (appMatches.isNotEmpty()) {
                item(key = "apps") {
                    Column {
                        SectionHeader("Apps")
                        TileGroup(1) {
                            Column {
                                appMatches.chunked(5).forEach { line -> AppRow(line) { onOpen(listOf(it.intent)) } }
                            }
                        }
                    }
                }
            }
            if (settingMatches.isNotEmpty()) {
                item(key = "settings") {
                    Column {
                        SectionHeader("Settings")
                        TileGroup(settingMatches.size) { i ->
                            val s = settingMatches[i]
                            ResultRow(Icons.Rounded.Settings, s.title) { onOpen(listOf(s.intent)) }
                        }
                    }
                }
            }
            item(key = "web") {
                Column {
                    SectionHeader("Web")
                    val rows = buildList {
                        website?.let { add(Triple(Icons.Rounded.Language, "Open ${it.host}", listOf(Intent(Intent.ACTION_VIEW, it)))) }
                        add(Triple(Icons.Rounded.Search, "Search Google for “$q”", SearchSources.webSearch(q)))
                    }
                    TileGroup(rows.size) { i ->
                        val (icon, label, intents) = rows[i]
                        ResultRow(icon, label) { onOpen(intents) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(apps: List<AppEntry>, onClick: (AppEntry) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)) {
        apps.forEach { app ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onClick(app) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val icon = rememberAppIcon(app.pkg)
                if (icon != null) {
                    Image(icon, contentDescription = null, modifier = Modifier.size(48.dp).clip(CircleShape))
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Text(app.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        repeat(5 - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun ResultRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
