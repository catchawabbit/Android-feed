package app.yourfeed

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log

/**
 * An invisible relay for everything opened from the feed. The feed lives in the launcher's window,
 * and Android won't let an app open another one from a window it doesn't own. For an instant this
 * activity is on screen as our own, so it may open the app, settings page or chat, then it
 * disappears without a trace in Recents.
 */
class LaunchActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Lend our right to open apps to intents made by other apps (needed since Android 14).
        val options = ActivityOptions.makeBasic().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }
        }.toBundle()
        try {
            @Suppress("DEPRECATION")
            val pending = intent.getParcelableExtra<PendingIntent>(EXTRA_PENDING_INTENT)
            @Suppress("DEPRECATION")
            val target = intent.getParcelableExtra<Intent>(EXTRA_INTENT)
            when {
                pending != null -> startIntentSender(pending.intentSender, null, 0, 0, 0, options)
                target != null -> startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options)
            }
        } catch (e: Exception) {
            Log.w("YourFeedLaunch", "Could not open", e)
        }
        finishAndRemoveTask()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_INTENT = "app.yourfeed.extra.INTENT"
        const val EXTRA_PENDING_INTENT = "app.yourfeed.extra.PENDING_INTENT"
    }
}
