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
 * Reports `activity`'s window layout once each change settles, after the frame that lays out the decor view. Changes
 * that land together, like a fold's new size, insets and configuration, make one report.
 */
internal class WindowLayoutTracker(private val activity: Activity) {
  private val decorView: View = activity.window.decorView
  private val windowInfoTracker = WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(activity))
  private val cover = WindowLayoutCover(activity)
  private var configuration = Configuration(activity.resources.configuration)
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
        override fun onConfigurationChanged(newConfig: Configuration) {
          coverIfLayoutChanges(newConfig)
          reportSoon()
        }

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
    cover.remove()
  }

  fun didMountViews() = cover.uncoverIfMounted()

  /**
   * Covers a foldable moving display and a tablet or unfolded foldable turning. A display move changes the smallest
   * width. Runs before the window lays out at its new size.
   */
  private fun coverIfLayoutChanges(newConfig: Configuration) {
    val previous = configuration
    configuration = Configuration(newConfig)
    val isDisplayMove =
        newConfig.smallestScreenWidthDp != previous.smallestScreenWidthDp &&
            WindowLayout.currentHingeStatus().let { it != null && it != "none" }
    val isRotation =
        newConfig.orientation != previous.orientation && newConfig.smallestScreenWidthDp == previous.smallestScreenWidthDp
    if (isDisplayMove) {
      cover.show(withSnapshot = false)
    } else if (isRotation && newConfig.smallestScreenWidthDp >= TABLET_SMALLEST_WIDTH_DP) {
      cover.show(withSnapshot = true)
    }
  }

  private fun reportSoon() {
    if (isReportScheduled) return
    isReportScheduled = true
    decorView.post {
      isReportScheduled = false
      if (!activity.isFinishing) cover.didReportLayout(WindowLayout.report(WindowLayout.read(activity, foldingFeature)))
    }
  }

  companion object {
    private const val TABLET_SMALLEST_WIDTH_DP = 600
  }
}
