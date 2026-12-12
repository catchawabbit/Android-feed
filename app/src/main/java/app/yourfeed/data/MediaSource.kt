package app.yourfeed.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlaying(
    val pkg: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val durationMs: Long,
    /** Position at [updatedAt] (elapsed-realtime clock); the UI moves it forward while playing. */
    val positionMs: Long,
    val updatedAt: Long,
    val speed: Float,
) {
    fun positionNow(): Long {
        if (!playing) return positionMs
        val moved = ((SystemClock.elapsedRealtime() - updatedAt) * speed).toLong()
        return (positionMs + moved).coerceIn(0, if (durationMs > 0) durationMs else Long.MAX_VALUE)
    }
}

/**
 * The phone's active media player (YouTube Music or any other), through media sessions.
 * Needs notification access, which Android uses to gate media sessions.
 */
object MediaSource {
    private const val TAG = "YourFeedMedia"

    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var controllers: List<MediaController> = emptyList()
    private var current: MediaController? = null

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = choose()
        override fun onMetadataChanged(metadata: MediaMetadata?) = choose()
        override fun onSessionDestroyed() = choose()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        watch(list.orEmpty())
    }

    /** Safe to call repeatedly; does nothing without notification access. */
    fun start(context: Context) {
        main.post {
            if (manager != null) return@post
            val msm = context.getSystemService(MediaSessionManager::class.java)
            val component = ComponentName(context, FeedNotificationListener::class.java)
            try {
                msm.addOnActiveSessionsChangedListener(sessionsListener, component, main)
                manager = msm
                watch(msm.getActiveSessions(component))
            } catch (e: SecurityException) {
                Log.i(TAG, "No notification access yet")
            }
        }
    }

    fun playPause() = current?.let {
        if (it.playbackState?.state == PlaybackState.STATE_PLAYING) it.transportControls.pause() else it.transportControls.play()
    }

    fun next() = current?.transportControls?.skipToNext()
    fun previous() = current?.transportControls?.skipToPrevious()
    fun seekTo(ms: Long) = current?.transportControls?.seekTo(ms)
    fun open(context: Context) {
        val c = current ?: return
        val intent = c.sessionActivity
        if (intent != null) Apps.send(intent, context, c.packageName) else Apps.open(context, c.packageName)
    }

    private fun watch(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list
        controllers.forEach { it.registerCallback(callback, main) }
        choose()
    }

    /** A playing session wins; otherwise the most recent one that has something loaded. */
    private fun choose() {
        val withMedia = controllers.filter { it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) != null }
        val pick = withMedia.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: withMedia.firstOrNull()
        current = pick
        _nowPlaying.value = pick?.let { c ->
            val meta = c.metadata!!
            val state = c.playbackState
            NowPlaying(
                pkg = c.packageName,
                title = meta.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                    ?: "",
                art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART),
                playing = state?.state == PlaybackState.STATE_PLAYING,
                durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION),
                positionMs = state?.position ?: 0,
                updatedAt = state?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
                speed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            )
        }
    }
}
