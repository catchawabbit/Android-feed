package app.yourfeed.overlay

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager
import com.google.android.libraries.launcherclient.ILauncherOverlay
import com.google.android.libraries.launcherclient.ILauncherOverlayCallback

/**
 * The service a feed-capable launcher (Lawnchair) binds to for its left-swipe page.
 * Binder calls arrive on a binder thread; all window work is moved to the main thread.
 */
class FeedOverlayService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var window: OverlayWindow? = null
    private var lastParams: WindowManager.LayoutParams? = null
    private var lastCallback: ILauncherOverlayCallback? = null

    private fun onMain(block: () -> Unit) {
        main.post(block)
    }

    private fun attach(params: WindowManager.LayoutParams?, callback: ILauncherOverlayCallback?) {
        window?.detach()
        window = null
        if (params?.token == null) return
        lastParams = params
        lastCallback = callback
        window = OverlayWindow(this, params, callback).also { it.attach() }
    }

    private fun detach() {
        window?.detach()
        window = null
    }

    private val binder = object : ILauncherOverlay.Stub() {
        override fun startScroll() = onMain { window?.startScroll() }

        override fun onScroll(progress: Float) = onMain { window?.onScroll(progress) }

        override fun endScroll() = onMain { window?.endScroll() }

        override fun windowAttached(
            attrs: WindowManager.LayoutParams?,
            callbacks: ILauncherOverlayCallback?,
            options: Int,
        ) = onMain { attach(attrs, callbacks) }

        override fun windowDetached(isChangingConfigurations: Boolean) = onMain { detach() }

        override fun closeOverlay(options: Int) = onMain { window?.close(animate = options and 1 != 0) }

        override fun onPause() = onMain { window?.pause() }

        override fun onResume() = onMain {
            // "Display over other apps" was switched on or off: rebuild the window as the right kind.
            if (window?.needsRebuild() == true) attach(lastParams, lastCallback)
            window?.resume()
        }

        override fun openOverlay(options: Int) = onMain { window?.open() }

        override fun requestVoiceDetection(start: Boolean) = Unit

        override fun getVoiceSearchLanguage(): String = "en-US"

        override fun isVoiceDetectionRunning(): Boolean = false

        override fun hasOverlayContent(): Boolean = true

        override fun windowAttached2(bundle: Bundle?, callbacks: ILauncherOverlayCallback?) {
            @Suppress("DEPRECATION")
            val params = bundle?.getParcelable<WindowManager.LayoutParams>("layout_params")
            onMain { attach(params, callbacks) }
        }

        override fun unusedMethod() = Unit

        override fun setActivityState(activityState: Int) = Unit

        override fun startSearch(data: ByteArray?, bundle: Bundle?): Boolean = false
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onUnbind(intent: Intent?): Boolean {
        onMain { detach() }
        return false
    }

    override fun onDestroy() {
        detach()
        super.onDestroy()
    }
}
