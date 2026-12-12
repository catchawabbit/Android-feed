package app.yourfeed.feed

import android.content.Context
import app.yourfeed.data.NewsSource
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

        /** Keeps the saved order, drops unknown ids and appends blocks added in newer versions. */
        fun merge(saved: List<String>): List<String> {
            val known = saved.filter { FeedRegistry.find(it) != null }.distinct()
            return known + FeedRegistry.ids.filter { it !in known }
        }
    }
}
