package app.yourfeed.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Root view of the overlay window. Handles the two ways of leaving the feed:
 * the back gesture and a horizontal swipe to the left.
 *
 * Swipes are measured in screen coordinates (rawX), because the view itself moves
 * with the finger while the feed slides closed.
 */
@SuppressLint("ViewConstructor")
class OverlayRootView(
    context: Context,
    private val listener: Listener,
) : FrameLayout(context) {

    interface Listener {
        fun onBack()
        fun onDragBy(dxPx: Float)
        fun onDragEnd(velocityX: Float)
        fun onFocusChanged(hasFocus: Boolean)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        listener.onFocusChanged(hasWindowFocus)
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var dragging = false
    private var tracker: VelocityTracker? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                lastX = ev.rawX
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> maybeStartDrag(ev)
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                lastX = ev.rawX
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) maybeStartDrag(ev)
                if (dragging) {
                    track(ev)
                    listener.onDragBy(ev.rawX - lastX)
                    lastX = ev.rawX
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    track(ev)
                    val velocity = tracker?.let {
                        it.computeCurrentVelocity(1000)
                        it.xVelocity
                    } ?: 0f
                    tracker?.recycle()
                    tracker = null
                    dragging = false
                    listener.onDragEnd(velocity)
                }
            }
        }
        return true
    }

    private fun maybeStartDrag(ev: MotionEvent) {
        val dx = ev.rawX - downX
        val dy = ev.rawY - downY
        if (!dragging && dx < -touchSlop && abs(dx) > abs(dy) * 1.5f) {
            dragging = true
            lastX = ev.rawX
            tracker?.recycle()
            tracker = VelocityTracker.obtain()
            parent?.requestDisallowInterceptTouchEvent(true)
        }
    }

    private fun track(ev: MotionEvent) {
        val copy = MotionEvent.obtain(ev)
        copy.setLocation(ev.rawX, ev.rawY)
        tracker?.addMovement(copy)
        copy.recycle()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) listener.onBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
