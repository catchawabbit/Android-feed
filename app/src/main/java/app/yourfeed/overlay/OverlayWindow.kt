package app.yourfeed.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.os.RemoteException
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.yourfeed.R
import app.yourfeed.data.Widgets
import app.yourfeed.feed.FeedData
import app.yourfeed.feed.TapsBlockedBanner
import app.yourfeed.feed.FeedScreen
import app.yourfeed.feed.FeedSettings
import app.yourfeed.ui.LocalGlass
import app.yourfeed.ui.YourFeedTheme
import java.util.function.Consumer
import com.google.android.libraries.launcherclient.ILauncherOverlayCallback
import kotlin.math.abs

/**
 * The feed's window, laid over the launcher as a child of the launcher's own window.
 *
 * Progress runs from 0 (closed, off-screen to the left) to 1 (fully open). The launcher drives
 * it while the user swipes on the home screen; the feed drives it on its own swipe, back gesture
 * and settle animation, and reports each step back so the launcher's home screen moves in step.
 */
class OverlayWindow(
    service: Context,
    launcherParams: WindowManager.LayoutParams,
    private val callback: ILauncherOverlayCallback?,
) : OverlayRootView.Listener {

    private val context: Context = ContextThemeWrapper(service, R.style.Theme_YourFeed)
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val owner = OverlayLifecycleOwner()
    private val root = OverlayRootView(context, this)

    /**
     * The feed's window belongs to the launcher's window, as Google's feed does: Android hides it
     * whenever the launcher is covered and shows it again when the launcher comes back. So Back
     * from anything opened from the feed lands in the feed, and the feed can never cover an app.
     */
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION,
        CLOSED_FLAGS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        token = launcherParams.token
        alpha = 0f
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
        windowAnimations = 0
        title = "YourFeedOverlay"
    }

    /** Whether the system can blur behind windows right now (off in battery saver, for one). */
    private val blurAvailable = mutableStateOf(windowManager.isCrossWindowBlurEnabled)
    private val blurListener = Consumer<Boolean> { enabled ->
        blurAvailable.value = enabled
        updateWindow()
    }

    private var progress = 0f

    override fun onFocusChanged(hasFocus: Boolean) = Unit

    private var animator: ValueAnimator? = null
    private var attached = false

    private val screenWidth: Float
        get() = (root.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels).toFloat()

    fun attach() {
        owner.onCreate()
        root.setViewTreeLifecycleOwner(owner)
        root.setViewTreeViewModelStoreOwner(owner)
        root.setViewTreeSavedStateRegistryOwner(owner)
        root.addView(
            ComposeView(context).apply {
                setContent {
                    val settings = remember { FeedSettings(context) }
                    val dark by settings.darkTheme.collectAsStateWithLifecycle(initialValue = true)
                    val blur by blurAvailable
                    YourFeedTheme(darkTheme = dark) {
                        // Frosted glass: a light tint over the blurred home screen. Without blur
                        // the tint gets stronger so the text stays readable.
                        val tint = MaterialTheme.colorScheme.surface.copy(alpha = if (blur) 0.38f else 0.86f)
                        CompositionLocalProvider(LocalGlass provides true) {
                            Surface(Modifier.fillMaxSize(), color = tint) {
                                FeedScreen(
                                    contentPadding = WindowInsets.systemBars.asPaddingValues(),
                                    header = {
                                        // Opening apps from the feed needs "Display over other apps".
                                        if (!Settings.canDrawOverlays(context)) item(key = "taps") { TapsBlockedBanner() }
                                    },
                                )
                            }
                        }
                    }
                }
            },
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        root.visibility = View.INVISIBLE
        try {
            windowManager.addView(root, params)
            attached = true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not add the overlay window", e)
            return
        }
        owner.onStart()
        Widgets.startListening(context)
        FeedData.refresh(context)
        windowManager.addCrossWindowBlurEnabledListener(context.mainExecutor, blurListener)
        try {
            // Bit 0 tells the launcher the feed is enabled and can be swiped to.
            callback?.overlayStatusChanged(1)
        } catch (e: RemoteException) {
            Log.w(TAG, "Launcher went away", e)
        }
    }

    fun detach() {
        animator?.cancel()
        animator = null
        Widgets.stopListening()
        owner.onDestroy()
        if (attached) {
            windowManager.removeCrossWindowBlurEnabledListener(blurListener)
            try {
                windowManager.removeViewImmediate(root)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Could not remove the overlay window", e)
            }
            attached = false
        }
    }

    // --- Driven by the launcher --------------------------------------------------------------

    fun startScroll() {
        animator?.cancel()
    }

    fun onScroll(value: Float) = setProgress(value, notifyLauncher = false)

    fun endScroll() = animateTo(if (progress > OPEN_THRESHOLD) 1f else 0f)

    fun open() = animateTo(1f)

    /** Called by the launcher, e.g. when Home is pressed: go to the plain home screen and stay there. */
    fun close(animate: Boolean) {
        if (animate) animateTo(0f) else setProgress(0f, notifyLauncher = true)
    }

    /** The launcher left the screen; the feed's window goes with it and stays open underneath. */
    fun pause() {
        animator?.cancel()
        if (progress > 0f && progress < 1f) setProgress(if (progress > 0.5f) 1f else 0f, notifyLauncher = true)
        owner.onPause()
    }

    fun resume() {
        if (progress >= 1f) {
            owner.onResume()
            FeedData.refresh(context)
        }
    }

    // --- Driven by the user inside the feed --------------------------------------------------

    override fun onBack() = close(animate = true)

    override fun onDragBy(dxPx: Float) {
        animator?.cancel()
        setProgress(progress + dxPx / screenWidth, notifyLauncher = true)
    }

    override fun onDragEnd(velocityX: Float) {
        val target = when {
            velocityX < -FLING_VELOCITY -> 0f
            velocityX > FLING_VELOCITY -> 1f
            progress > 0.5f -> 1f
            else -> 0f
        }
        animateTo(target)
    }

    // --- Internals -----------------------------------------------------------------------------

    private fun animateTo(target: Float) {
        animator?.cancel()
        if (abs(progress - target) < 0.001f) {
            setProgress(target, notifyLauncher = true)
            return
        }
        animator = ValueAnimator.ofFloat(progress, target).apply {
            duration = (300 * abs(target - progress)).toLong().coerceAtLeast(120L)
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { setProgress(it.animatedValue as Float, notifyLauncher = true) }
            start()
        }
    }

    private fun setProgress(value: Float, notifyLauncher: Boolean) {
        if (!attached) return
        progress = value.coerceIn(0f, 1f)
        root.translationX = -(1f - progress) * screenWidth
        updateWindow()
        val wasOpen = owner.isResumed
        if (progress >= 1f) owner.onResume() else owner.onPause()
        // Fresh data every time the feed is opened.
        if (progress >= 1f && !wasOpen) FeedData.refresh(context)
        if (notifyLauncher) {
            try {
                callback?.overlayScrollChanged(progress)
            } catch (e: RemoteException) {
                Log.w(TAG, "Launcher went away", e)
            }
        }
    }

    /**
     * Window flags follow the progress: a closed feed must not take touches or focus away from
     * the home screen, and the blur behind the feed grows as it slides in.
     */
    private fun updateWindow() {
        if (!attached) return
        val shown = progress > 0f
        root.visibility = if (shown) View.VISIBLE else View.INVISIBLE
        val radius = if (shown && blurAvailable.value) (progress * MAX_BLUR).toInt() else 0
        var flags = if (shown) OPEN_FLAGS else CLOSED_FLAGS
        if (radius > 0) flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        // Android blocks touches that pass through another app's window unless it is at most
        // 80% opaque. Keep the window fully transparent while closed and below that limit while
        // the launcher is still handling the swipe, so the home screen never stops responding.
        val alpha = when {
            !shown -> 0f
            progress >= 1f -> 1f
            else -> minOf(progress * 1.6f, MAX_PASS_THROUGH_ALPHA)
        }
        if (params.flags == flags && params.blurBehindRadius == radius && params.alpha == alpha) return
        params.flags = flags
        params.blurBehindRadius = radius
        params.alpha = alpha
        windowManager.updateViewLayout(root, params)
    }

    private companion object {
        const val TAG = "YourFeedOverlay"
        const val OPEN_THRESHOLD = 0.3f
        const val FLING_VELOCITY = 1000f
        const val MAX_BLUR = 90
        const val MAX_PASS_THROUGH_ALPHA = 0.8f

        const val OPEN_FLAGS = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS

        const val CLOSED_FLAGS = OPEN_FLAGS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
    }
}
