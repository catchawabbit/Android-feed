package app.yourfeed.feed

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One block of the feed: a built-in section or the widget area.
 * Every block is registered here once; order and visibility are stored per user in [FeedSettings].
 */
data class FeedBlock(
    val id: String,
    val title: String,
    val icon: ImageVector,
    /** Build stage in which real data arrives (see the build plan). */
    val stage: Int,
    /** Where the data will come from, shown on the placeholder until then. */
    val source: String,
)

object FeedRegistry {
    const val AT_A_GLANCE = "glance"
    const val SEARCH = "search"
    const val RIGHT_NOW = "now"

    /**
     * The feed's own sections, in their default order. They only cover what no single app's widget
     * can: things that combine several sources. Everything else (Gmail, Outlook, To Do, Keep,
     * FotMob, theScore...) is a widget the user adds.
     */
    val all: List<FeedBlock> = listOf(
        FeedBlock(SEARCH, "Search", Icons.Rounded.Search, 0, "Google search and voice search"),
        FeedBlock(AT_A_GLANCE, "At a glance", Icons.Rounded.Today, 1, "Date, weather and next event"),
        FeedBlock(RIGHT_NOW, "Right now", Icons.Rounded.FlashOn, 1, "Only what matters this moment"),
        FeedBlock("apps", "Apps", Icons.Rounded.Apps, 1, "Suggested and recent apps"),
        FeedBlock("messages", "Messages & calls", Icons.Rounded.Chat, 1, "Calls, SMS, WhatsApp, Telegram, Signal"),
        FeedBlock("next", "Up next", Icons.Rounded.Event, 1, "All calendars on the phone"),
        FeedBlock("weather", "Forecast", Icons.Rounded.WbSunny, 1, "Hourly and 5-day forecast"),
        FeedBlock("media", "Now playing", Icons.Rounded.MusicNote, 1, "YouTube Music and other players"),
        FeedBlock("photo", "On this day", Icons.Rounded.PhotoLibrary, 1, "Photos on the phone"),
        FeedBlock("screen", "Screen time", Icons.Rounded.HourglassEmpty, 1, "Android usage access"),
        FeedBlock("stocks", "Stocks", Icons.Rounded.ShowChart, 3, "IBKR and Trade Republic in one total"),
    )

    val ids: List<String> = all.map { it.id }

    private val byId = all.associateBy { it.id }

    /** Widgets aren't in [all]; each one the user adds becomes its own block. */
    fun find(id: String): FeedBlock? = byId[id]
        ?: if (id.startsWith(app.yourfeed.data.Widgets.PREFIX)) FeedBlock(id, "Widget", Icons.Rounded.Widgets, 1, "") else null

    /** Sections that are built. The rest stay out of the feed until their stage arrives. */
    private val built = setOf(SEARCH, AT_A_GLANCE, RIGHT_NOW, "apps", "weather", "media", "next", "messages", "screen", "photo")

    /** Why a section can't be shown yet, or null if it can. */
    fun unavailableReason(id: String): String? {
        val block = find(id) ?: return "Unknown"
        return when {
            id.startsWith(app.yourfeed.data.Widgets.PREFIX) -> null
            id !in built -> if (block.stage <= 1) "Coming in the next build" else "Coming in stage ${block.stage}"
            // Media controls need notification access, which only the full version has.
            id == "media" && !app.yourfeed.data.Access.notificationsAvailable -> "Needs Your Feed Full"
            else -> null
        }
    }
}
