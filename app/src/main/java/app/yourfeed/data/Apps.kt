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

    /**
     * Opens [intent]. From the feed, which is not an activity, the launch goes through
     * [app.yourfeed.LaunchActivity]: Android only lets an app open others from an activity of its
     * own on screen, the way Smartspacer opens apps from its launcher feed. Returns false when
     * nothing on the phone handles the intent.
     */
    fun start(context: Context, intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (context is android.app.Activity) {
            return try {
                context.startActivity(intent)
                true
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "Nothing handles $intent")
                false
            } catch (e: SecurityException) {
                Log.w(TAG, "Not allowed to start $intent", e)
                false
            }
        }
        if (intent.resolveActivity(context.packageManager) == null) {
            Log.w(TAG, "Nothing handles $intent")
            return false
        }
        return relay(context) { putExtra(app.yourfeed.LaunchActivity.EXTRA_INTENT, intent) }
    }

    /** Fires a notification's or widget's tap action, which opens the exact chat or item. */
    fun send(pendingIntent: PendingIntent?, fallbackContext: Context, fallbackPkg: String) {
        if (pendingIntent == null || !relay(fallbackContext) { putExtra(app.yourfeed.LaunchActivity.EXTRA_PENDING_INTENT, pendingIntent) }) {
            open(fallbackContext, fallbackPkg)
        }
    }

    private fun relay(context: Context, fill: Intent.() -> Unit): Boolean = try {
        context.startActivity(
            Intent(context, app.yourfeed.LaunchActivity::class.java).apply(fill).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_NO_ANIMATION,
            ),
        )
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "Could not open the launch relay", e)
        false
    }
}
