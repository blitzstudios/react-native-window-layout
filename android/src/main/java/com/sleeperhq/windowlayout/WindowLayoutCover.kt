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
 * Covers `activity`'s window while it changes in a way that changes the app's layout's structure, until JS has mounted
 * views for the new layout: black as a foldable moves display, as the display waking would show; turning, the window as
 * it was. Mirrors the iOS controller's cover.
 */
internal class WindowLayoutCover(private val activity: Activity) {
  private val decorView = activity.window.decorView as ViewGroup
  private val handler = Handler(Looper.getMainLooper())
  private var cover: FrameLayout? = null
  private var snapshot: Bitmap? = null
  /** The layout whose views have to be mounted before the cover comes off: the latest reported while it's up. */
  private var coveredLayoutId = 0
  private var isUncovering = false
  private val fallback = Runnable { uncover() }

  /** `withSnapshot` shows the window as it is now, at the size it is now, centered, so it turns with the window. */
  fun show(withSnapshot: Boolean) {
    remove()
    val cover =
        FrameLayout(activity).apply {
          setBackgroundColor(Color.BLACK)
          isClickable = true
          importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    // Copied before the cover draws: the window's surface still holds the frame it's leaving.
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
   * The window's surface rather than its views drawn again, which software drawing can't do with the hardware bitmaps
   * React Native's images use. Left black if the copy fails.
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
    /** How long the cover waits for JS to render before coming off regardless, as when JS is reloading. */
    private const val TIMEOUT_MS = 2000L
    private const val FADE_DURATION_MS = 200L
    /** The marker is mounted near the root, so a shallow search finds it without walking the whole tree. */
    private const val MARKER_SEARCH_DEPTH = 16
    private const val MARKER_TEST_ID_PREFIX = "window-layout-"
  }
}
