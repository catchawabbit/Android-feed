package app.yourfeed.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class AppUsage(val pkg: String, val label: String, val minutes: Int)

data class ScreenTime(
    val totalMinutes: Int,
    val yesterdayMinutes: Int,
    val unlocks: Int,
    val top: List<AppUsage>,
)

object ScreenTimeSource {
    suspend fun today(context: Context): ScreenTime? = withContext(Dispatchers.IO) {
        if (!Access.usage(context)) return@withContext null
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val zone = ZoneId.systemDefault()
        val todayStart = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
        val yesterdayStart = LocalDate.now().minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()

        val today = foreground(usm, todayStart, now)
        val yesterday = foreground(usm, yesterdayStart, todayStart)
        val hidden = launcherPackages(context) + context.packageName
        val visible = today.first.filterKeys { it !in hidden }
        ScreenTime(
            totalMinutes = (visible.values.sum() / 60_000).toInt(),
            yesterdayMinutes = (yesterday.first.filterKeys { it !in hidden }.values.sum() / 60_000).toInt(),
            unlocks = today.second,
            top = visible.entries
                .sortedByDescending { it.value }
                .take(3)
                .map { AppUsage(it.key, Apps.label(context, it.key), (it.value / 60_000).toInt()) },
        )
    }

    /** Foreground time per app from resume/pause events, and the number of unlocks. */
    private fun foreground(usm: UsageStatsManager, from: Long, to: Long): Pair<Map<String, Long>, Int> {
        val events = usm.queryEvents(from, to)
        val totals = HashMap<String, Long>()
        val resumedAt = HashMap<String, Long>()
        var unlocks = 0
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> resumedAt[e.packageName] = e.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = resumedAt.remove(e.packageName) ?: continue
                    totals[e.packageName] = (totals[e.packageName] ?: 0) + (e.timeStamp - start)
                }
                UsageEvents.Event.KEYGUARD_HIDDEN -> unlocks++
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    // Screen off ends whatever was in front.
                    resumedAt.forEach { (pkg, start) -> totals[pkg] = (totals[pkg] ?: 0) + (e.timeStamp - start) }
                    resumedAt.clear()
                }
            }
        }
        resumedAt.forEach { (pkg, start) -> totals[pkg] = (totals[pkg] ?: 0) + (to - start) }
        return totals to unlocks
    }

    /** Every installed home app: time on the home screen or in Recents isn't app use. */
    private fun launcherPackages(context: Context): Set<String> {
        val home = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.toSet()
    }
}
