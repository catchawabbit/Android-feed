package app.yourfeed.data

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Settings

/** What the feed has been allowed to read. Checked fresh each time; the user can change it any time. */
object Access {
    fun has(context: Context, permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun location(context: Context) = has(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    fun calendar(context: Context) = has(context, Manifest.permission.READ_CALENDAR)
    fun callLog(context: Context) = has(context, Manifest.permission.READ_CALL_LOG)
    fun photos(context: Context) = has(context, Manifest.permission.READ_MEDIA_IMAGES)
    fun bluetooth(context: Context) = has(context, Manifest.permission.BLUETOOTH_CONNECT)

    /** True in the full version, which can ask for notification access at all. */
    val notificationsAvailable: Boolean get() = app.yourfeed.BuildConfig.NOTIFICATION_ACCESS

    /** Needed for messages from chat apps and for the media controls. */
    fun notifications(context: Context): Boolean {
        if (!notificationsAvailable) return false
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val mine = ComponentName(context, FeedNotificationListener::class.java)
        return enabled.split(':').mapNotNull { ComponentName.unflattenFromString(it) }.any { it == mine }
    }

    fun usage(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
