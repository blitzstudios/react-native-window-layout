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

/** `WindowLayout` to JS: each layout as it's reported, and the one last reported on request. */
@OptIn(UnstableReactNativeAPI::class)
@ReactModule(name = WindowLayoutModule.NAME)
internal class WindowLayoutModule(reactContext: ReactApplicationContext) :
    NativeWindowLayoutSpec(reactContext), LifecycleEventListener {
  private var tracker: WindowLayoutTracker? = null
  private var trackedActivity: Activity? = null
  private var mountListenerUIManager: UIManager? = null

  // Started before JS, the module can report a layout before JS has connected its events; JS reads the latest with
  // getLayout() as it starts.
  private val onLayout: (WritableMap) -> Unit = { layout -> if (mEventEmitterCallback != null) emitOnLayoutDidChange(layout) }

  /** Called on the UI thread after each native mount. */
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

  /** Fabric's UI manager only exists once the instance has started, after this module may have been created. */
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
