package app.yourfeed.data

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.URLEncoder
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class NewsItem(val title: String, val source: String, val link: String, val time: Long, val topic: String)

object NewsSource {
    /** The user's starting topics, taken from their Google interests. Editable in Settings. */
    val defaultTopics = listOf(
        "Product design",
        "Usability",
        "Smartwatch",
        "Microsoft Surface",
        "Marvel games",
        "Home automation",
        "AI automation",
        "Industrial automation",
    )

    /** Sites read directly, in addition to the topics. */
    private val sites = listOf(
        "Nielsen Norman Group" to "https://www.nngroup.com/feed/rss/",
        "Smashing Magazine" to "https://www.smashingmagazine.com/feed/",
    )

    /**
     * Headlines from Google News for each topic (stories from any outlet, as in Discover) plus the
     * design sites. Mixed so every topic gets a turn, then newest first. Failed feeds are skipped.
     */
    suspend fun load(topics: List<String>, perTopic: Int = 2, total: Int = 10): List<NewsItem> =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val topicFeeds = topics.map { topic ->
                    async {
                        val q = URLEncoder.encode("$topic when:3d", "UTF-8")
                        fetch("https://news.google.com/rss/search?q=$q&hl=en-US&gl=US&ceid=US:en", topic, null)
                    }
                }
                val siteFeeds = sites.map { (name, url) -> async { fetch(url, "Design", name) } }
                val perFeed = (topicFeeds + siteFeeds).awaitAll().map { it.sortedByDescending { item -> item.time }.take(perTopic) }
                val seen = HashSet<String>()
                perFeed.flatten()
                    .sortedByDescending { it.time }
                    .filter { seen.add(it.title.lowercase().take(60)) }
                    .take(total)
            }
        }

    private fun fetch(url: String, topic: String, siteName: String?): List<NewsItem> = runCatching {
        parse(Http.get(url), topic, siteName)
    }.getOrDefault(emptyList())

    private fun parse(xml: String, topic: String, siteName: String?): List<NewsItem> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(xml.reader())
        val items = mutableListOf<NewsItem>()
        var inItem = false
        var title = ""
        var link = ""
        var date = ""
        var source = ""
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "item" -> {
                        inItem = true
                        title = ""; link = ""; date = ""; source = ""
                    }
                    "title" -> if (inItem) title = parser.nextText()
                    "link" -> if (inItem) link = parser.nextText()
                    "pubDate" -> if (inItem) date = parser.nextText()
                    "source" -> if (inItem) source = parser.nextText()
                }
                XmlPullParser.END_TAG -> if (parser.name == "item") {
                    inItem = false
                    // Google News titles end with " - Outlet"; the outlet is shown separately.
                    val outlet = siteName ?: source.ifBlank { title.substringAfterLast(" - ", "") }
                    val clean = if (outlet.isNotBlank()) title.removeSuffix(" - $outlet") else title
                    if (clean.isNotBlank() && link.isNotBlank()) {
                        items += NewsItem(clean.trim(), outlet, link.trim(), parseDate(date), topic)
                    }
                }
            }
        }
        return items
    }

    private fun parseDate(s: String): Long = runCatching {
        ZonedDateTime.parse(s.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
    }.getOrDefault(0L)
}
