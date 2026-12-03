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

  /** After each native mount: the cover comes off once the layout it waits for is mounted. */
  fun didMountViews() = cover.uncoverIfMounted()

  /**
   * Arrives before the window lays out at its new size, so the window still shows the layout it's leaving. A foldable
   * moving display changes its smallest width; turning a tablet or an unfolded foldable changes the layout's
   * structure, as a phone's doesn't.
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
