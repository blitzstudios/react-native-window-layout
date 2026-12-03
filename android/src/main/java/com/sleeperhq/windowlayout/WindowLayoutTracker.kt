package com.sleeperhq.windowlayout

import android.app.Activity
import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo

/**
 * Decides when `activity`'s window layout is reported: once a change to it has settled, with the changes that land
 * together (a fold resizes the window, moves its insets and changes the configuration) reported together. Each is
 * followed by a layout of the window's decor view, so a report waits for the end of the frame that lays it out.
 */
internal class WindowLayoutTracker(private val activity: Activity) {
  private val decorView: View = activity.window.decorView
  private val windowInfoTracker = WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(activity))
  private var foldingFeature: FoldingFeature? = null
  private var isReportScheduled = false

  private val onLayoutChange =
      View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> reportSoon() }

  private val onWindowLayoutInfo =
      Consumer<WindowLayoutInfo> { info ->
        foldingFeature = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
        reportSoon()
      }

  private val onConfiguration =
      object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) = reportSoon()

        @Deprecated("Deprecated in Java") override fun onLowMemory() = Unit
      }

  fun start() {
    decorView.addOnLayoutChangeListener(onLayoutChange)
    windowInfoTracker.addWindowLayoutInfoListener(activity, ContextCompat.getMainExecutor(activity), onWindowLayoutInfo)
    activity.registerComponentCallbacks(onConfiguration)
    reportSoon()
  }

  fun stop() {
    decorView.removeOnLayoutChangeListener(onLayoutChange)
    windowInfoTracker.removeWindowLayoutInfoListener(onWindowLayoutInfo)
    activity.unregisterComponentCallbacks(onConfiguration)
  }

  private fun reportSoon() {
    if (isReportScheduled) return
    isReportScheduled = true
    decorView.post {
      isReportScheduled = false
      if (!activity.isFinishing) WindowLayout.report(WindowLayout.read(activity, foldingFeature))
    }
  }
}
