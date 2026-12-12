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

    /**
     * A widget's taps start their app through the context its view was made with, so the view
     * gets one that tells the feed, which then steps aside just as it does for its own sections.
     */
    fun createView(context: Context, widgetId: Int, info: AppWidgetProviderInfo): AppWidgetHostView =
        host(context).createView(LaunchReportingContext(context), widgetId, info)

    /**
     * A widget button can also just play, pause or refresh. So the feed only steps aside once
     * usage records show another app came to the front; without usage access it steps aside anyway.
     */
    private fun reportIfAppOpened(context: Context) {
        if (!Access.usage(context)) {
            Apps.onLaunched?.invoke()
            return
        }
        val since = System.currentTimeMillis() - 200
        val usage = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
        val homes = context.packageManager.queryIntentActivities(
            android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0,
        ).map { it.activityInfo.packageName }.toSet() + context.packageName
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var tries = 0
        val check = object : Runnable {
            override fun run() {
                val events = usage.queryEvents(since, System.currentTimeMillis() + 1000)
                val event = android.app.usage.UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    if (event.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED && event.packageName !in homes) {
                        Apps.onLaunched?.invoke()
                        return
                    }
                }
                if (++tries < CHECKS) handler.postDelayed(this, CHECK_EVERY_MS)
            }
        }
        handler.postDelayed(check, CHECK_EVERY_MS)
    }

    private const val CHECKS = 12
    private const val CHECK_EVERY_MS = 150L

    private class LaunchReportingContext(base: Context) : android.content.ContextWrapper(base) {
        override fun startIntentSender(
            intent: android.content.IntentSender,
            fillInIntent: android.content.Intent?,
            flagsMask: Int,
            flagsValues: Int,
            extraFlags: Int,
        ) {
            super.startIntentSender(intent, fillInIntent, flagsMask, flagsValues, extraFlags)
            reportIfAppOpened(this)
        }

        override fun startIntentSender(
            intent: android.content.IntentSender,
            fillInIntent: android.content.Intent?,
            flagsMask: Int,
            flagsValues: Int,
            extraFlags: Int,
            options: android.os.Bundle?,
        ) {
            super.startIntentSender(intent, fillInIntent, flagsMask, flagsValues, extraFlags, options)
            reportIfAppOpened(this)
        }

        override fun startActivity(intent: android.content.Intent) {
            super.startActivity(intent)
            reportIfAppOpened(this)
        }

        override fun startActivity(intent: android.content.Intent, options: android.os.Bundle?) {
            super.startActivity(intent, options)
            reportIfAppOpened(this)
        }
    }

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
