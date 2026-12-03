package com.sleeperhq.windowlayout

import android.app.Activity
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.UIManager
import com.facebook.react.bridge.UIManagerListener
import com.facebook.react.bridge.UiThreadUtil
import com.facebook.react.bridge.WritableMap
import com.facebook.react.common.annotations.UnstableReactNativeAPI
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.common.UIManagerType

/** Sends each layout reported to JS, and lifts the cover once JS has mounted a new layout. */
@OptIn(UnstableReactNativeAPI::class)
@ReactModule(name = WindowLayoutModule.NAME)
internal class WindowLayoutModule(reactContext: ReactApplicationContext) :
    NativeWindowLayoutSpec(reactContext), LifecycleEventListener {
  private var tracker: WindowLayoutTracker? = null
  private var trackedActivity: Activity? = null
  private var mountListenerUIManager: UIManager? = null

  // Layouts reported before JS connects its events are read with getLayout() when JS starts.
  private val onLayout: (WritableMap) -> Unit = { layout -> if (mEventEmitterCallback != null) emitOnLayoutDidChange(layout) }

  private val mountListener =
      object : UIManagerListener {
        override fun willDispatchViewUpdates(uiManager: UIManager) = Unit

        override fun willMountItems(uiManager: UIManager) = Unit

        override fun didMountItems(uiManager: UIManager) {
          tracker?.didMountViews()
        }

        override fun didDispatchMountItems(uiManager: UIManager) = Unit

        override fun didScheduleMountItems(uiManager: UIManager) = Unit
      }

  override fun initialize() {
    super.initialize()
    WindowLayout.addListener(onLayout)
    reactApplicationContext.addLifecycleEventListener(this)
    track(reactApplicationContext.currentActivity)
  }

  override fun invalidate() {
    WindowLayout.removeListener(onLayout)
    reactApplicationContext.removeLifecycleEventListener(this)
    mountListenerUIManager?.removeUIManagerEventListener(mountListener)
    mountListenerUIManager = null
    UiThreadUtil.runOnUiThread { track(null) }
    super.invalidate()
  }

  override fun getLayout(): WritableMap? = WindowLayout.currentLayout()

  override fun onHostResume() = track(reactApplicationContext.currentActivity)

  override fun onHostPause() = Unit

  override fun onHostDestroy() = track(null)

  private fun track(activity: Activity?) {
    UiThreadUtil.runOnUiThread {
      listenForMounts()
      if (activity == trackedActivity) return@runOnUiThread
      tracker?.stop()
      tracker = activity?.let { WindowLayoutTracker(it).apply { start() } }
      trackedActivity = activity
    }
  }

  /** Fabric's UI manager exists only once the instance has started, which can be after this module is created. */
  private fun listenForMounts() {
    if (mountListenerUIManager != null) return
    val uiManager = UIManagerHelper.getUIManager(reactApplicationContext, UIManagerType.FABRIC) ?: return
    uiManager.addUIManagerEventListener(mountListener)
    mountListenerUIManager = uiManager
  }

  companion object {
    const val NAME = "WindowLayout"
  }
}
