package app.yourfeed.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Process
import android.util.Log

/**
 * Hosts widgets from other apps inside the feed. Each widget the user adds gets an id from
 * Android; the feed stores it in its section order as "widget:<id>".
 */
object Widgets {
    private const val TAG = "YourFeedWidgets"
    private const val HOST_ID = 0x5946
    const val PREFIX = "widget:"

    @Volatile
    private var host: AppWidgetHost? = null

    fun host(context: Context): AppWidgetHost =
        host ?: synchronized(this) { host ?: AppWidgetHost(context.applicationContext, HOST_ID).also { host = it } }

    fun manager(context: Context): AppWidgetManager = AppWidgetManager.getInstance(context)

    fun blockId(widgetId: Int) = "$PREFIX$widgetId"
    fun widgetId(blockId: String): Int? = blockId.removePrefix(PREFIX).toIntOrNull()?.takeIf { blockId.startsWith(PREFIX) }

    fun info(context: Context, widgetId: Int): AppWidgetProviderInfo? = manager(context).getAppWidgetInfo(widgetId)

    /** Widget name and the app it comes from, e.g. "Month view · Calendar". */
    fun label(context: Context, widgetId: Int): String {
        val info = info(context, widgetId) ?: return "Removed widget"
        val app = Apps.label(context, info.provider.packageName)
        val name = info.loadLabel(context.packageManager)
        return if (name.equals(app, ignoreCase = true)) app else "$name · $app"
    }

    /** Every widget the phone's apps offer, by app name then widget name. */
    fun available(context: Context): List<AppWidgetProviderInfo> =
        manager(context).getInstalledProvidersForProfile(Process.myUserHandle())
            .sortedWith(compareBy({ Apps.label(context, it.provider.packageName).lowercase() }, { it.loadLabel(context.packageManager) }))

    fun createView(context: Context, widgetId: Int, info: AppWidgetProviderInfo): AppWidgetHostView =
        host(context).createView(context, widgetId, info)

    fun delete(context: Context, widgetId: Int) {
        runCatching { host(context).deleteAppWidgetId(widgetId) }
    }

    private var listeners = 0

    /** Widgets only update while their host listens; the feed listens while its window exists. */
    fun startListening(context: Context) {
        if (listeners++ == 0) {
            try {
                host(context).startListening()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Could not start the widget host", e)
            }
        }
    }

    fun stopListening() {
        if (listeners > 0 && --listeners == 0) {
            runCatching { host?.stopListening() }
        }
    }
}
