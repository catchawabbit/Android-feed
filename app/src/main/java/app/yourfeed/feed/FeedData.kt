package app.yourfeed.feed

import android.content.Context
import android.os.SystemClock
import android.util.Log
import app.yourfeed.data.AppsNow
import app.yourfeed.data.Call
import app.yourfeed.data.CalendarEvent
import app.yourfeed.data.CalendarSource
import app.yourfeed.data.CallsSource
import app.yourfeed.data.FeedNotificationListener
import app.yourfeed.data.MediaSource
import app.yourfeed.data.Memory
import app.yourfeed.data.NewsItem
import app.yourfeed.data.NewsSource
import app.yourfeed.data.PhotosSource
import app.yourfeed.data.RecentAppsSource
import app.yourfeed.data.ScreenTime
import app.yourfeed.data.ScreenTimeSource
import app.yourfeed.data.Status
import app.yourfeed.data.StatusSource
import app.yourfeed.data.Weather
import app.yourfeed.data.WeatherSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Everything the feed shows, kept in memory and refreshed each time the feed opens.
 * Phone data is re-read every time (it is fast); weather and news at most every 15 minutes.
 */
object FeedData {
    private const val TAG = "YourFeedData"
    private const val NETWORK_INTERVAL = 15 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _weather = MutableStateFlow<Weather?>(null)
    private val _events = MutableStateFlow<List<CalendarEvent>>(emptyList())
    private val _calls = MutableStateFlow<List<Call>>(emptyList())
    private val _status = MutableStateFlow<Status?>(null)
    private val _screenTime = MutableStateFlow<ScreenTime?>(null)
    private val _memories = MutableStateFlow<List<Memory>>(emptyList())
    private val _news = MutableStateFlow<List<NewsItem>>(emptyList())
    private val _apps = MutableStateFlow<AppsNow?>(null)
    private val _loadingNetwork = MutableStateFlow(false)
    private val _refreshes = MutableStateFlow(0)

    val weather: StateFlow<Weather?> = _weather.asStateFlow()
    val events: StateFlow<List<CalendarEvent>> = _events.asStateFlow()
    val calls: StateFlow<List<Call>> = _calls.asStateFlow()
    val status: StateFlow<Status?> = _status.asStateFlow()
    val screenTime: StateFlow<ScreenTime?> = _screenTime.asStateFlow()
    val memories: StateFlow<List<Memory>> = _memories.asStateFlow()
    val news: StateFlow<List<NewsItem>> = _news.asStateFlow()
    val apps: StateFlow<AppsNow?> = _apps.asStateFlow()
    val loadingNetwork: StateFlow<Boolean> = _loadingNetwork.asStateFlow()

    /** Counts refreshes, so the UI re-checks what access it has after the user changes a permission. */
    val refreshes: StateFlow<Int> = _refreshes.asStateFlow()
    val messages get() = FeedNotificationListener.messages
    val nowPlaying get() = MediaSource.nowPlaying

    private var lastNetwork = 0L
    private var lastMemoriesDay = -1L

    fun refresh(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        _refreshes.value++
        MediaSource.start(app)
        FeedNotificationListener.refresh()
        scope.launch {
            guard("status") { _status.value = StatusSource.read(app) }
            guard("calendar") { _events.value = CalendarSource.upcoming(app) }
            guard("calls") { _calls.value = CallsSource.recent(app) }
            guard("screen time") { _screenTime.value = ScreenTimeSource.today(app) }
            guard("apps") { _apps.value = RecentAppsSource.load(app) }
            val day = java.time.LocalDate.now().toEpochDay()
            if (force || day != lastMemoriesDay || _memories.value.isEmpty()) {
                guard("photos") { _memories.value = PhotosSource.onThisDay(app) }
                lastMemoriesDay = day
            }
        }
        val now = SystemClock.elapsedRealtime()
        if (force || lastNetwork == 0L || now - lastNetwork > NETWORK_INTERVAL) {
            lastNetwork = now
            scope.launch {
                _loadingNetwork.value = true
                var weatherOk = false
                launch {
                    guard("weather") {
                        WeatherSource.load(app)?.let {
                            _weather.value = it
                            weatherOk = true
                        }
                    }
                }.join()
                // A failed load is retried the next time the feed opens, not 15 minutes later.
                if (!weatherOk) lastNetwork = 0L
                guard("news") {
                    val topics = FeedSettings(app).newsTopics.first()
                    val items = NewsSource.load(topics)
                    if (items.isNotEmpty()) _news.value = items else lastNetwork = 0L
                }
                _loadingNetwork.value = false
            }
        }
    }

    private inline fun guard(what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not load $what", e)
        }
    }
}
