package com.sleeperhq.windowlayout

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import com.facebook.react.R

/**
 * Covers `activity`'s window until JS has mounted views for a new layout. It's black while a foldable moves display, and
 * shows the window as it was while a tablet or unfolded foldable turns.
 */
internal class WindowLayoutCover(private val activity: Activity) {
  private val decorView = activity.window.decorView as ViewGroup
  private val handler = Handler(Looper.getMainLooper())
  private var cover: FrameLayout? = null
  private var snapshot: Bitmap? = null
  /** The latest layout reported while the cover is up. It has to be mounted before the cover comes off. */
  private var coveredLayoutId = 0
  private var isUncovering = false
  private val fallback = Runnable { uncover() }

  /** `withSnapshot` shows the window as it is now, centered at its current size. */
  fun show(withSnapshot: Boolean) {
    remove()
    val cover =
        FrameLayout(activity).apply {
          setBackgroundColor(Color.BLACK)
          isClickable = true
          importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    // Copied before the cover draws, while the surface still holds the frame being left.
    if (withSnapshot && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) copySnapshot(cover)
    decorView.addView(cover, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    this.cover = cover
    coveredLayoutId = 0
    scheduleFallback()
  }

  fun didReportLayout(layoutId: Int) {
    if (cover == null || isUncovering) return
    coveredLayoutId = layoutId
    scheduleFallback()
    uncoverIfMounted()
  }

  fun uncoverIfMounted() {
    if (cover == null || isUncovering || coveredLayoutId == 0 || !isLayoutMounted(coveredLayoutId)) return
    uncover()
  }

  fun remove() {
    handler.removeCallbacks(fallback)
    cover?.let {
      it.animate().cancel()
      decorView.removeView(it)
    }
    cover = null
    snapshot?.recycle()
    snapshot = null
    coveredLayoutId = 0
    isUncovering = false
  }

  /**
   * Copies the window's surface. Drawing the views again in software fails on the hardware bitmaps React Native's images
   * use. The cover stays black if the copy fails.
   */
  @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
  private fun copySnapshot(cover: FrameLayout) {
    val width = decorView.width
    val height = decorView.height
    if (width == 0 || height == 0) return
    val bitmap =
        try {
          Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
          return
        }
    try {
      PixelCopy.request(
          activity.window,
          bitmap,
          { result ->
            if (result != PixelCopy.SUCCESS || this.cover !== cover) {
              bitmap.recycle()
              return@request
            }
            snapshot = bitmap
            cover.addView(
                ImageView(activity).apply {
                  setImageBitmap(bitmap)
                  scaleType = ImageView.ScaleType.CENTER
                },
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
            )
          },
          handler,
      )
    } catch (e: IllegalArgumentException) {
      bitmap.recycle()
    }
  }

  private fun uncover() {
    handler.removeCallbacks(fallback)
    val cover = cover ?: return
    if (isUncovering) return
    isUncovering = true
    coveredLayoutId = 0
    cover.animate().alpha(0f).setDuration(FADE_DURATION_MS).withEndAction {
      // A change that began during the fade put up a cover of its own.
      if (this.cover === cover) remove()
    }
  }

  private fun scheduleFallback() {
    handler.removeCallbacks(fallback)
    handler.postDelayed(fallback, TIMEOUT_MS)
  }

  private fun isLayoutMounted(layoutId: Int): Boolean {
    val testId = "$MARKER_TEST_ID_PREFIX$layoutId"
    var level = listOf<View>(decorView)
    repeat(MARKER_SEARCH_DEPTH) {
      val next = mutableListOf<View>()
      for (view in level) {
        if (view !== cover && view.getTag(R.id.react_test_id) == testId) return true
        if (view is ViewGroup && view !== cover) {
          for (i in 0 until view.childCount) next.add(view.getChildAt(i))
        }
      }
      if (next.isEmpty()) return false
      level = next
    }
    return false
  }

  companion object {
    /** How long the cover waits for JS to mount the new layout. JS can take that long while it reloads. */
    private const val TIMEOUT_MS = 2000L
    private const val FADE_DURATION_MS = 200L
    /** How deep the marker search goes. The marker is mounted near the root. */
    private const val MARKER_SEARCH_DEPTH = 16
    private const val MARKER_TEST_ID_PREFIX = "window-layout-"
  }
}
