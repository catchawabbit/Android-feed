package app.yourfeed

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.yourfeed.data.Widgets
import app.yourfeed.feed.FeedSettings
import app.yourfeed.settings.SettingsScreen
import app.yourfeed.settings.WidgetPicker
import app.yourfeed.ui.YourFeedTheme
import kotlinx.coroutines.launch

/**
 * Opening the app from the app drawer shows Settings: access, feed layout and widgets.
 * The left-swipe page itself is served by [app.yourfeed.overlay.FeedOverlayService].
 */
class MainActivity : ComponentActivity() {

    private var picking by mutableStateOf(false)

    /** Opened from the feed's Add widget button: go straight back to the home screen when done. */
    private var pickerFromFeed = false
    /** Counts requests to jump to Edit feed, so each tap on the feed's button scrolls again. */
    private var editFeedRequests by mutableIntStateOf(0)

    /** The widget being added while Android asks for permission or the widget's setup screen is open. */
    private var pendingWidget: Pair<Int, AppWidgetProviderInfo>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val settings = remember { FeedSettings(this) }
            val dark by settings.darkTheme.collectAsStateWithLifecycle(initialValue = true)
            YourFeedTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    val padding = WindowInsets.systemBars.asPaddingValues()
                    if (picking) {
                        WidgetPicker(padding, onPick = ::addWidget, onBack = ::closePicker)
                    } else {
                        SettingsScreen(padding, onAddWidget = { picking = true }, editFeedRequest = editFeedRequests)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** The feed's buttons open this screen straight on the widget picker or on Edit feed. */
    private fun handle(intent: Intent?) {
        when (intent?.getStringExtra(EXTRA_SHOW)) {
            SHOW_WIDGET_PICKER -> {
                picking = true
                pickerFromFeed = true
            }
            SHOW_EDIT_FEED -> {
                picking = false
                editFeedRequests++
            }
        }
        intent?.removeExtra(EXTRA_SHOW)
    }

    // --- Adding a widget: allocate an id, get permission to bind it, run its setup, then save. ---

    private fun addWidget(info: AppWidgetProviderInfo) {
        val id = Widgets.host(this).allocateAppWidgetId()
        pendingWidget = id to info
        val manager = Widgets.manager(this)
        if (manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
            configure(id, info)
        } else {
            // Android asks once: "Allow Your Feed to create widgets and access their data?"
            val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            @Suppress("DEPRECATION")
            startActivityForResult(ask, REQUEST_BIND)
        }
    }

    private fun configure(id: Int, info: AppWidgetProviderInfo) {
        val optional = info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info.configure == null || optional) {
            finishAdding(id, info)
            return
        }
        try {
            Widgets.host(this).startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_CONFIGURE, null)
        } catch (e: ActivityNotFoundException) {
            finishAdding(id, info)
        } catch (e: SecurityException) {
            Log.w(TAG, "Widget setup screen refused to open", e)
            finishAdding(id, info)
        }
    }

    private fun finishAdding(id: Int, info: AppWidgetProviderInfo) {
        pendingWidget = null
        // Tall widgets start large, everything else medium; the user can change it in Edit feed.
        val tallDp = info.minHeight / resources.displayMetrics.density
        val size = if (tallDp > 180) 2 else 1
        lifecycleScope.launch { FeedSettings(this@MainActivity).addWidget(id, size) }
        closePicker()
    }

    private fun closePicker() {
        picking = false
        if (pickerFromFeed) {
            pickerFromFeed = false
            finish()
        }
    }

    private fun cancelAdding() {
        pendingWidget?.let { (id, _) -> Widgets.delete(this, id) }
        pendingWidget = null
    }

    @Deprecated("Widget binding and setup still report back through activity results")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val (id, info) = pendingWidget ?: return
        when (requestCode) {
            REQUEST_BIND -> if (resultCode == RESULT_OK) configure(id, info) else cancelAdding()
            REQUEST_CONFIGURE -> if (resultCode == RESULT_OK) finishAdding(id, info) else cancelAdding()
        }
    }

    companion object {
        private const val EXTRA_SHOW = "show"
        const val SHOW_WIDGET_PICKER = "widgets"
        const val SHOW_EDIT_FEED = "edit"

        fun open(context: android.content.Context, show: String) {
            app.yourfeed.data.Apps.start(
                context,
                Intent(context, MainActivity::class.java)
                    .putExtra(EXTRA_SHOW, show)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }

        private const val TAG = "YourFeed"
        private const val REQUEST_BIND = 41
        private const val REQUEST_CONFIGURE = 42
    }
}
