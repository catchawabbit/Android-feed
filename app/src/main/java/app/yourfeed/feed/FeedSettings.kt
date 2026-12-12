package app.yourfeed.feed

import android.content.Context
import app.yourfeed.data.NewsSource
import app.yourfeed.data.Widgets
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.feedStore: DataStore<Preferences> by preferencesDataStore(name = "feed")

/** The user's feed layout: block order, hidden blocks and theme. */
class FeedSettings(context: Context) {
    private val store = context.applicationContext.feedStore

    val order: Flow<List<String>> = store.data.map { prefs ->
        merge(prefs[ORDER]?.split(',')?.filter { it.isNotBlank() }.orEmpty())
    }

    val hidden: Flow<Set<String>> = store.data.map { prefs -> prefs[HIDDEN].orEmpty() }

    val darkTheme: Flow<Boolean> = store.data.map { prefs -> prefs[DARK] ?: true }

    /** Widget heights by widget id: 0 small, 1 medium, 2 large. */
    val widgetSizes: Flow<Map<Int, Int>> = store.data.map { prefs -> decodeSizes(prefs[WIDGET_SIZES]) }

    /** Adds a widget to the feed just below At a glance, where it is easy to find and move. */
    suspend fun addWidget(widgetId: Int, size: Int) {
        store.edit { prefs ->
            val order = merge(prefs[ORDER]?.split(',')?.filter { it.isNotBlank() }.orEmpty()).toMutableList()
            val at = order.indexOf(FeedRegistry.AT_A_GLANCE).let { if (it < 0) 0 else it + 1 }
            order.add(at, Widgets.blockId(widgetId))
            prefs[ORDER] = order.joinToString(",")
            prefs[WIDGET_SIZES] = encodeSizes(decodeSizes(prefs[WIDGET_SIZES]) + (widgetId to size))
        }
    }

    suspend fun removeWidget(widgetId: Int) {
        store.edit { prefs ->
            prefs[ORDER] = merge(prefs[ORDER]?.split(',')?.filter { it.isNotBlank() }.orEmpty())
                .filter { it != Widgets.blockId(widgetId) }
                .joinToString(",")
            prefs[WIDGET_SIZES] = encodeSizes(decodeSizes(prefs[WIDGET_SIZES]) - widgetId)
        }
    }

    suspend fun setWidgetSize(widgetId: Int, size: Int) {
        store.edit { prefs -> prefs[WIDGET_SIZES] = encodeSizes(decodeSizes(prefs[WIDGET_SIZES]) + (widgetId to size)) }
    }

    /** News topics, in the user's order. Starts from their Google interests. */
    val newsTopics: Flow<List<String>> = store.data.map { prefs ->
        prefs[TOPICS]?.split('\n')?.filter { it.isNotBlank() } ?: NewsSource.defaultTopics
    }

    suspend fun setNewsTopics(topics: List<String>) {
        store.edit { it[TOPICS] = topics.joinToString("\n") }
    }

    suspend fun setOrder(ids: List<String>) {
        store.edit { it[ORDER] = ids.joinToString(",") }
    }

    suspend fun setHidden(id: String, hidden: Boolean) {
        store.edit { prefs ->
            val current = prefs[HIDDEN].orEmpty()
            prefs[HIDDEN] = if (hidden) current + id else current - id
        }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        store.edit { it[DARK] = dark }
    }

    companion object {
        private val ORDER = stringPreferencesKey("order")
        private val HIDDEN = stringSetPreferencesKey("hidden")
        private val DARK = booleanPreferencesKey("dark")
        private val TOPICS = stringPreferencesKey("news_topics")
        private val WIDGET_SIZES = stringPreferencesKey("widget_sizes")

        private fun decodeSizes(s: String?): Map<Int, Int> = s.orEmpty().split(',').mapNotNull {
            val parts = it.split(':')
            if (parts.size != 2) null else (parts[0].toIntOrNull() ?: return@mapNotNull null) to (parts[1].toIntOrNull() ?: 1)
        }.toMap()

        private fun encodeSizes(m: Map<Int, Int>) = m.entries.joinToString(",") { "${it.key}:${it.value}" }

        /** Keeps the saved order, drops unknown ids and appends blocks added in newer versions. */
        fun merge(saved: List<String>): List<String> {
            val known = saved.filter { FeedRegistry.find(it) != null || it.startsWith(Widgets.PREFIX) }.distinct()
            val result = known.toMutableList()
            // A section added in a newer version goes right after the section before it in the
            // default order, so it appears where it was designed to rather than at the bottom.
            FeedRegistry.ids.forEachIndexed { i, id ->
                if (id in result) return@forEachIndexed
                val before = FeedRegistry.ids.take(i).lastOrNull { it in result }
                result.add(if (before == null) 0 else result.indexOf(before) + 1, id)
            }
            return result
        }
    }
}
