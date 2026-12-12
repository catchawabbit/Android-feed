package app.yourfeed.overlay

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner

/**
 * The overlay window is not an Activity, so Compose has no lifecycle, view-model store or
 * saved state to attach to. This class provides all three and is driven by the overlay's
 * open/close state.
 */
class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val viewModelStore: ViewModelStore = ViewModelStore()
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    val isResumed: Boolean get() = registry.currentState == Lifecycle.State.RESUMED

    fun onCreate() {
        if (registry.currentState != Lifecycle.State.INITIALIZED) return
        savedState.performRestore(null)
        move(Lifecycle.State.CREATED)
    }

    fun onStart() = move(Lifecycle.State.STARTED)

    fun onResume() = move(Lifecycle.State.RESUMED)

    fun onPause() {
        if (registry.currentState == Lifecycle.State.RESUMED) move(Lifecycle.State.STARTED)
    }

    fun onDestroy() {
        val state = registry.currentState
        if (state == Lifecycle.State.INITIALIZED || state == Lifecycle.State.DESTROYED) return
        move(Lifecycle.State.DESTROYED)
        viewModelStore.clear()
    }

    private fun move(target: Lifecycle.State) {
        val state = registry.currentState
        if (state == Lifecycle.State.DESTROYED || state == target) return
        if (state == Lifecycle.State.INITIALIZED && target != Lifecycle.State.CREATED) {
            registry.currentState = Lifecycle.State.CREATED
        }
        registry.currentState = target
    }
}
