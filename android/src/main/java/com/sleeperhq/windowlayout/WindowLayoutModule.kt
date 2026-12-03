package com.sleeperhq.windowlayout

import android.app.Activity
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.UiThreadUtil
import com.facebook.react.bridge.WritableMap
import com.facebook.react.module.annotations.ReactModule

/** `WindowLayout` to JS: each layout as it's reported, and the one last reported on request. */
@ReactModule(name = WindowLayoutModule.NAME)
internal class WindowLayoutModule(reactContext: ReactApplicationContext) :
    NativeWindowLayoutSpec(reactContext), LifecycleEventListener {
  private var tracker: WindowLayoutTracker? = null
  private var trackedActivity: Activity? = null

  private val onLayout: (WritableMap) -> Unit = { layout -> emitOnLayoutDidChange(layout) }

  override fun initialize() {
    super.initialize()
    WindowLayout.addListener(onLayout)
    reactApplicationContext.addLifecycleEventListener(this)
    track(reactApplicationContext.currentActivity)
  }

  override fun invalidate() {
    WindowLayout.removeListener(onLayout)
    reactApplicationContext.removeLifecycleEventListener(this)
    UiThreadUtil.runOnUiThread { track(null) }
    super.invalidate()
  }

  override fun getLayout(): WritableMap? = WindowLayout.currentLayout()

  override fun onHostResume() = track(reactApplicationContext.currentActivity)

  override fun onHostPause() = Unit

  override fun onHostDestroy() = track(null)

  private fun track(activity: Activity?) {
    UiThreadUtil.runOnUiThread {
      if (activity == trackedActivity) return@runOnUiThread
      tracker?.stop()
      tracker = activity?.let { WindowLayoutTracker(it).apply { start() } }
      trackedActivity = activity
    }
  }

  companion object {
    const val NAME = "WindowLayout"
  }
}
