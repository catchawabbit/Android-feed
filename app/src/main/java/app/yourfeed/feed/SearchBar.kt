package app.yourfeed.feed

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.yourfeed.R
import app.yourfeed.data.Apps
import app.yourfeed.data.Pkg
import app.yourfeed.ui.tileColor

/**
 * Pill-shaped search bar, as on the Pixel home screen. Tapping it opens Google search;
 * the microphone opens voice search.
 */
@Composable
fun SearchBar() {
    val context = LocalContext.current
    Surface(
        shape = CircleShape,
        color = tileColor(),
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(56.dp),
    ) {
        Row(
            Modifier.clickable { openSearch(context) }.padding(start = 20.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Search",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { openVoiceSearch(context) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_mic),
                    contentDescription = "Voice search",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun openSearch(context: Context) {
    launchFirst(
        context,
        // The Google app's own search screen, as the Pixel home screen opens it.
        Intent("android.search.action.GLOBAL_SEARCH").setPackage(Pkg.GOOGLE),
        Intent(Intent.ACTION_WEB_SEARCH).setPackage(Pkg.GOOGLE),
        Intent("android.search.action.GLOBAL_SEARCH"),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
    )
}

private fun openVoiceSearch(context: Context) {
    launchFirst(
        context,
        Intent(RecognizerIntent.ACTION_WEB_SEARCH).setPackage(Pkg.GOOGLE),
        Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE),
        Intent(RecognizerIntent.ACTION_WEB_SEARCH),
    )
}

/** Starts the first intent some app can handle. */
private fun launchFirst(context: Context, vararg intents: Intent) {
    intents.firstOrNull { Apps.start(context, it) }
}
