package app.yourfeed

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourfeed.feed.FeedScreen
import app.yourfeed.feed.FeedSettings
import app.yourfeed.ui.YourFeedTheme

/**
 * Opening the app from the app drawer shows the same feed, with setup steps on top.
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
                    FeedScreen(
                        contentPadding = WindowInsets.systemBars.asPaddingValues(),
                        header = { item(key = "setup") { SetupCard() } },
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupCard() {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.padding(top = 16.dp),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Make this your left-swipe page", style = MaterialTheme.typography.titleMedium)
            Text(
                "1. Install Lawnchair and set it as your home app.\n" +
                    "2. In Lawnchair settings, open Feed (Feed provider) and choose Your Feed.\n" +
                    "3. Swipe right on the home screen.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FilledTonalButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/LawnchairLauncher/lawnchair/releases"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
            ) { Text("Get Lawnchair") }
        }
    }
}
