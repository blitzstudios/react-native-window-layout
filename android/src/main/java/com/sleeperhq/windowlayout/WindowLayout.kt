package com.sleeperhq.windowlayout

import android.app.Activity
import android.content.pm.PackageManager
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowMetricsCalculator
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.WritableMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * The layout of the app's window as one snapshot, the Android side of the iOS `WindowLayout`: its size, its safe area,
 * the screen and the scale and font scale it renders at and, on a foldable, the fold. Sizes are in density-independent
 * pixels, as React Native lays out in. `WindowLayoutTracker` decides when one is read.
 */
internal object WindowLayout {
  data class Size(val width: Double, val height: Double)

  data class Layout(
    val hingeStatus: String,
    val isUnfolded: Boolean,
    val window: Size,
    val screen: Size,
    val insets: Insets,
    val scale: Double,
    val fontScale: Double,
  )

  private val lock = Any()
  private var reported: Layout? = null
  private var reportedId = 0
  private val listeners = CopyOnWriteArraySet<(WritableMap) -> Unit>()

  fun addListener(listener: (WritableMap) -> Unit) {
    listeners.add(listener)
  }

  fun removeListener(listener: (WritableMap) -> Unit) {
    listeners.remove(listener)
  }

  /** The hinge status of the layout last reported, or null until one is. */
  fun currentHingeStatus(): String? = synchronized(lock) { reported?.hingeStatus }

  /** The layout last reported, as JS reads it, or null until one is. */
  fun currentLayout(): WritableMap? =
      synchronized(lock) { reported?.let { toMap(it, reportedId) } }

  /**
   * The last layout reported as React Native's Dimensions hold it, or null until one is. See
   * `WindowLayoutDeviceInfoModule`.
   */
  fun reactNativeDimensions(): Map<String, Any>? = synchronized(lock) { reported?.let { dimensionsOf(it) } }

  fun dimensionsOf(layout: Layout): Map<String, Any> {
    fun metrics(size: Size) =
        mapOf("width" to size.width, "height" to size.height, "scale" to layout.scale, "fontScale" to layout.fontScale)
    return mapOf("window" to metrics(layout.window), "screen" to metrics(layout.screen))
  }

  /** Reports `layout` if it differs from the last; returns its id. */
  fun report(layout: Layout): Int {
    val id: Int
    synchronized(lock) {
      if (layout == reported) return reportedId
      reported = layout
      id = ++reportedId
    }
    listeners.forEach { it(toMap(layout, id)) }
    return id
  }

  /** Reads the layout of `activity`'s window. Call on the main thread. */
  fun read(activity: Activity, foldingFeature: FoldingFeature?): Layout {
    val calculator = WindowMetricsCalculator.getOrCreate()
    val window = calculator.computeCurrentWindowMetrics(activity).bounds
    val screen = calculator.computeMaximumWindowMetrics(activity).bounds
    val resources = activity.resources
    val density = resources.displayMetrics.density.toDouble()
    val rootInsets = ViewCompat.getRootWindowInsets(activity.window.decorView)
    val insets =
        rootInsets?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            ?: Insets.NONE
    val isFoldable =
        foldingFeature != null || activity.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
    // Unfolded, the fold runs through the window; folded, the app is on a display without one.
    val hingeStatus =
        when {
          !isFoldable -> "none"
          foldingFeature == null -> "closed"
          foldingFeature.state == FoldingFeature.State.HALF_OPENED -> "partiallyOpen"
          else -> "fullyOpen"
        }
    fun dp(px: Int) = px / density
    return Layout(
        hingeStatus = hingeStatus,
        isUnfolded = foldingFeature != null,
        window = Size(dp(window.width()), dp(window.height())),
        screen = Size(dp(screen.width()), dp(screen.height())),
        insets = Insets.of(insets.left, insets.top, insets.right, insets.bottom),
        scale = density,
        fontScale = resources.configuration.fontScale.toDouble(),
    )
  }

  private fun toMap(layout: Layout, id: Int): WritableMap {
    val density = layout.scale
    return Arguments.createMap().apply {
      putInt("layoutId", id)
      putString("hingeStatus", layout.hingeStatus)
      putBoolean("isUnfolded", layout.isUnfolded)
      putNull("verticalBarEdge")
      putMap(
          "windowSize",
          Arguments.createMap().apply {
            putDouble("width", layout.window.width)
            putDouble("height", layout.window.height)
          },
      )
      putMap(
          "safeAreaInsets",
          Arguments.createMap().apply {
            putDouble("top", layout.insets.top / density)
            putDouble("right", layout.insets.right / density)
            putDouble("bottom", layout.insets.bottom / density)
            putDouble("left", layout.insets.left / density)
          },
      )
      putMap(
          "screenSize",
          Arguments.createMap().apply {
            putDouble("width", layout.screen.width)
            putDouble("height", layout.screen.height)
          },
      )
      putDouble("scale", layout.scale)
      putDouble("fontScale", layout.fontScale)
    }
  }
}
