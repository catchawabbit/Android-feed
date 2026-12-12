package app.yourfeed.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

data class AppsNow(val suggested: List<String>, val recent: List<String>)

/**
 * Recently used and suggested apps, from Android's usage records (the same access Screen time uses).
 * Suggestions are the apps most often opened around this time of day, on the same kind of day
 * (weekday or weekend), over the last four weeks.
 */
object RecentAppsSource {
    private val ignored = setOf("com.android.systemui", "com.google.android.permissioncontroller", "android")

    suspend fun load(context: Context, recentCount: Int = 5, suggestedCount: Int = 0): AppsNow? = withContext(Dispatchers.IO) {
        if (!Access.usage(context)) return@withContext null
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val skip = ignored + context.packageName + launchers(context)
        val launchable = HashMap<String, Boolean>()
        fun ok(pkg: String) = pkg !in skip &&
            launchable.getOrPut(pkg) { context.packageManager.getLaunchIntentForPackage(pkg) != null }

        // Most recent first, one entry per app.
        val lastUsed = LinkedHashMap<String, Long>()
        val score = HashMap<String, Double>()
        val zone = ZoneId.systemDefault()
        val nowTime = ZonedDateTime.now(zone)
        val nowMinute = nowTime.hour * 60 + nowTime.minute
        val weekendNow = nowTime.dayOfWeek == DayOfWeek.SATURDAY || nowTime.dayOfWeek == DayOfWeek.SUNDAY

        val events = usm.queryEvents(now - 28L * 24 * 3600_000, now)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType != UsageEvents.Event.ACTIVITY_RESUMED) continue
            val pkg = e.packageName
            if (!ok(pkg)) continue
            lastUsed[pkg] = e.timeStamp
            // Opens within 90 minutes of the current time of day count towards a suggestion,
            // more when closer and when it was the same kind of day.
            val t = Instant.ofEpochMilli(e.timeStamp).atZone(zone)
            val minute = t.hour * 60 + t.minute
            val gap = minOf(abs(minute - nowMinute), 1440 - abs(minute - nowMinute))
            if (gap <= 90) {
                val weekend = t.dayOfWeek == DayOfWeek.SATURDAY || t.dayOfWeek == DayOfWeek.SUNDAY
                score[pkg] = (score[pkg] ?: 0.0) + (1.0 - gap / 120.0) * (if (weekend == weekendNow) 2.0 else 1.0)
            }
        }
        val recent = lastUsed.entries.sortedByDescending { it.value }.map { it.key }.take(recentCount)
        // Suggestions skip the apps already at the front of Recent, so the two rows don't repeat.
        val suggested = score.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .filter { it !in recent.take(suggestedCount) }
            .take(suggestedCount)
        AppsNow(suggested, recent)
    }

    private fun launchers(context: Context): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.toSet()
    }
}
