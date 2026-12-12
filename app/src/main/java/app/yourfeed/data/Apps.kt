package app.yourfeed.data

import android.app.ActivityOptions
import android.app.PendingIntent
import android.os.Build
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log

/** Package names of the apps the feed shows and opens. */
object Pkg {
    const val CALENDAR = "com.google.android.calendar"
    const val CLOCK = "com.google.android.deskclock"
    const val DIALER = "com.google.android.dialer"
    const val MESSAGES = "com.google.android.apps.messaging"
    const val WHATSAPP = "com.whatsapp"
    const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val TELEGRAM = "org.telegram.messenger"
    const val SIGNAL = "org.thoughtcrime.securesms"
    const val YT_MUSIC = "com.google.android.apps.youtube.music"
    const val PHOTOS = "com.google.android.apps.photos"
    const val WELLBEING = "com.google.android.apps.wellbeing"
    const val GOOGLE_NEWS = "com.google.android.apps.magazines"
    const val GOOGLE = "com.google.android.googlequicksearchbox"

    val messaging = setOf(MESSAGES, WHATSAPP, WHATSAPP_BUSINESS, TELEGRAM, SIGNAL, "org.telegram.plus")
}

object Apps {
    private const val TAG = "YourFeedApps"

    /** Set by the feed window: told after every app the feed opens, so the feed can get out of the way. */
    @Volatile
    var onLaunched: (() -> Unit)? = null

    fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getApplicationInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun label(context: Context, pkg: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pkg.substringAfterLast('.')
    }

    /** Opens an app's main screen. Returns false if it is not installed. */
    fun open(context: Context, pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return start(context, intent)
    }

    fun openUri(context: Context, uri: String): Boolean = start(context, Intent(Intent.ACTION_VIEW, Uri.parse(uri)))

    fun start(context: Context, intent: Intent): Boolean = try {
        // The feed runs outside an activity, so every launch needs a new task.
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        onLaunched?.invoke()
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Nothing handles $intent")
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed to start $intent", e)
        false
    }

    /** Fires a notification's tap action, which opens the exact chat or item. */
    fun send(pendingIntent: PendingIntent?, fallbackContext: Context, fallbackPkg: String) {
        try {
            if (pendingIntent != null) {
                // Since Android 14 the sender must say it lends its right to open apps to the intent.
                val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                        .toBundle()
                } else {
                    null
                }
                pendingIntent.send(fallbackContext, 0, null, null, null, null, options)
                onLaunched?.invoke()
                return
            }
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "Notification action was cancelled", e)
        }
        open(fallbackContext, fallbackPkg)
    }
}
