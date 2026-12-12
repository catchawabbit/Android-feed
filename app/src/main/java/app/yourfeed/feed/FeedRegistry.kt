package app.yourfeed.feed

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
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
        FeedBlock(AT_A_GLANCE, "At a glance", Icons.Rounded.DateRange, 1, "Date, weather and next event"),
        FeedBlock("travel", "Travel", Icons.Rounded.Place, 3, "Flights and hotels from Gmail and Outlook"),
        FeedBlock("weather", "Weather", Icons.Rounded.Star, 1, "Open-Meteo"),
        FeedBlock("media", "Now playing", Icons.Rounded.PlayArrow, 1, "YouTube Music and other players"),
        FeedBlock("next", "Up next", Icons.Rounded.DateRange, 1, "All calendars on the phone"),
        FeedBlock("commute", "Commute", Icons.Rounded.LocationOn, 3, "Google Maps travel times"),
        FeedBlock("messages", "Messages & calls", Icons.Rounded.Call, 1, "Calls, SMS, WhatsApp, Telegram, Signal"),
        FeedBlock("gmail", "Gmail", Icons.Rounded.Email, 2, "Gmail unread and important"),
        FeedBlock("outlook", "Outlook", Icons.Rounded.MailOutline, 2, "Outlook unread and flagged"),
        FeedBlock("tasks", "Tasks", Icons.Rounded.CheckCircle, 2, "Microsoft To Do and Keep reminders"),
        FeedBlock("widgets", "Widgets", Icons.Rounded.Add, 1, "Widgets from any app, placed anywhere"),
        FeedBlock("screen", "Screen time", Icons.Rounded.Phone, 1, "Android usage access"),
        FeedBlock("teams", "Your teams", Icons.Rounded.ThumbUp, 3, "Liverpool, Bayern, Cowboys, 49ers, Mavericks, Lakers"),
        FeedBlock("parcels", "Packages", Icons.Rounded.ShoppingCart, 3, "17TRACK and shipping emails"),
        FeedBlock("stocks", "Stocks", Icons.Rounded.List, 3, "TradingView list, IBKR, Trade Republic"),
        FeedBlock("photo", "On this day", Icons.Rounded.Face, 1, "Photos on the phone"),
        FeedBlock("news", "News", Icons.Rounded.Notifications, 1, "Your RSS sources"),
        FeedBlock("reddit", "Reddit", Icons.Rounded.Person, 1, "Your subreddits"),
    )

    val ids: List<String> = all.map { it.id }

    private val byId = all.associateBy { it.id }

    fun find(id: String): FeedBlock? = byId[id]
}
