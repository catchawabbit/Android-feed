package app.yourfeed.feed

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SportsSoccer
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

    val all: List<FeedBlock> = listOf(
        FeedBlock(SEARCH, "Search", Icons.Rounded.Search, 0, "Google search and voice search"),
        FeedBlock(AT_A_GLANCE, "At a glance", Icons.Rounded.Today, 1, "Date, weather and next event"),
        FeedBlock("travel", "Travel", Icons.Rounded.FlightTakeoff, 3, "Flights and hotels from Gmail and Outlook"),
        FeedBlock("weather", "Weather", Icons.Rounded.WbSunny, 1, "Open-Meteo"),
        FeedBlock("media", "Now playing", Icons.Rounded.MusicNote, 1, "YouTube Music and other players"),
        FeedBlock("next", "Up next", Icons.Rounded.Event, 1, "All calendars on the phone"),
        FeedBlock("commute", "Commute", Icons.Rounded.DirectionsCar, 3, "Google Maps travel times"),
        FeedBlock("messages", "Messages & calls", Icons.Rounded.Chat, 1, "Calls, SMS, WhatsApp, Telegram, Signal"),
        FeedBlock("gmail", "Gmail", Icons.Rounded.Email, 2, "Gmail unread and important"),
        FeedBlock("outlook", "Outlook", Icons.Rounded.MailOutline, 2, "Outlook unread and flagged"),
        FeedBlock("tasks", "Tasks", Icons.Rounded.CheckCircle, 2, "Microsoft To Do and Keep reminders"),
        FeedBlock("widgets", "Widgets", Icons.Rounded.Widgets, 1, "Widgets from any app, placed anywhere"),
        FeedBlock("screen", "Screen time", Icons.Rounded.HourglassEmpty, 1, "Android usage access"),
        FeedBlock("teams", "Your teams", Icons.Rounded.SportsSoccer, 3, "Liverpool, Man City, Bayern, Cowboys, 49ers, Mavericks, Lakers, national teams"),
        FeedBlock("parcels", "Packages", Icons.Rounded.LocalShipping, 3, "17TRACK and shipping emails"),
        FeedBlock("stocks", "Stocks", Icons.Rounded.ShowChart, 3, "TradingView list, IBKR, Trade Republic"),
        FeedBlock("photo", "On this day", Icons.Rounded.PhotoLibrary, 1, "Photos on the phone"),
        FeedBlock("news", "News", Icons.Rounded.Language, 1, "Your topics, from Google News and design sites"),
    )

    val ids: List<String> = all.map { it.id }

    private val byId = all.associateBy { it.id }

    fun find(id: String): FeedBlock? = byId[id]
}
