package com.sleeperhq.windowlayout

import com.facebook.fbreact.specs.NativeDeviceInfoSpec
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.views.view.isEdgeToEdgeFeatureFlagOn

/**
 * React Native's `DeviceInfo`, overriding its own, with its dimensions taken from `WindowLayout`: the constants JS
 * starts with come from the layout reported when it loads, and it never sends dimensions of its own, which React Native
 * does from its root view and on resume at its own moments. JS sets `Dimensions` from each layout it applies instead.
 */
@ReactModule(name = NativeDeviceInfoSpec.NAME)
internal class WindowLayoutDeviceInfoModule(private val reactContext: ReactApplicationContext) :
    NativeDeviceInfoSpec(reactContext) {

  override fun getTypedExportedConstants(): Map<String, Any> {
    val dimensions =
        WindowLayout.reactNativeDimensions()
            ?: reactContext.currentActivity?.let { WindowLayout.dimensionsOf(WindowLayout.read(it, null)) }
            ?: fallbackDimensions()
    return mapOf("Dimensions" to dimensions, "isEdgeToEdge" to isEdgeToEdgeFeatureFlagOn)
  }

  /** Before there's an activity: the display, as React Native would have it. */
  private fun fallbackDimensions(): Map<String, Any> {
    val metrics = reactContext.resources.displayMetrics
    val size =
        mapOf(
            "width" to metrics.widthPixels / metrics.density.toDouble(),
            "height" to metrics.heightPixels / metrics.density.toDouble(),
            "scale" to metrics.density.toDouble(),
            "fontScale" to reactContext.resources.configuration.fontScale.toDouble(),
        )
    return mapOf("window" to size, "screen" to size)
  }
}
