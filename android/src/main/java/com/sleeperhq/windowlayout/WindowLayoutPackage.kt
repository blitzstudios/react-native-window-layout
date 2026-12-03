package com.sleeperhq.windowlayout

import com.facebook.fbreact.specs.NativeDeviceInfoSpec
import com.facebook.react.BaseReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.module.model.ReactModuleInfo
import com.facebook.react.module.model.ReactModuleInfoProvider

class WindowLayoutPackage : BaseReactPackage() {
  override fun getModule(name: String, reactContext: ReactApplicationContext): NativeModule? =
      when (name) {
        WindowLayoutModule.NAME -> WindowLayoutModule(reactContext)
        NativeDeviceInfoSpec.NAME -> WindowLayoutDeviceInfoModule(reactContext)
        else -> null
      }

  override fun getReactModuleInfoProvider(): ReactModuleInfoProvider = ReactModuleInfoProvider {
    mapOf(
        // Started with React Native rather than when JS first asks, so the window has reported a layout by the time
        // JS reads it at startup.
        WindowLayoutModule.NAME to
            ReactModuleInfo(
                WindowLayoutModule.NAME,
                WindowLayoutModule::class.java.name,
                false, // canOverrideExistingModule
                true, // needsEagerInit
                false, // isCxxModule
                true, // isTurboModule
            ),
        // Replaces React Native's own DeviceInfo, so dimensions have one source.
        NativeDeviceInfoSpec.NAME to
            ReactModuleInfo(
                NativeDeviceInfoSpec.NAME,
                WindowLayoutDeviceInfoModule::class.java.name,
                true, // canOverrideExistingModule
                false, // needsEagerInit
                false, // isCxxModule
                true, // isTurboModule
            ),
    )
  }
}
