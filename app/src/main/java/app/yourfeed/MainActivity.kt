package app.yourfeed

import android.os.Bundle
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.feed.FeedSettings
import app.yourfeed.settings.SettingsScreen
import app.yourfeed.ui.YourFeedTheme

/**
 * Opening the app from the app drawer shows Settings: access, feed layout, news topics.
 * The left-swipe page itself is served by [app.yourfeed.overlay.FeedOverlayService].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings = remember { FeedSettings(this) }
            val dark by settings.darkTheme.collectAsStateWithLifecycle(initialValue = true)
            YourFeedTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    SettingsScreen(contentPadding = WindowInsets.systemBars.asPaddingValues())
                }
            }
        }
    }
}
