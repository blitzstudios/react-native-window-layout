package com.sleeperhq.windowlayout

import com.facebook.react.BaseReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.module.model.ReactModuleInfo
import com.facebook.react.module.model.ReactModuleInfoProvider

class WindowLayoutPackage : BaseReactPackage() {
  override fun getModule(name: String, reactContext: ReactApplicationContext): NativeModule? =
      when (name) {
        WindowLayoutModule.NAME -> WindowLayoutModule(reactContext)
        else -> null
      }

  override fun getReactModuleInfoProvider(): ReactModuleInfoProvider = ReactModuleInfoProvider {
    mapOf(
        // Created as React Native starts, ahead of JS, to have a layout ready for JS to read at startup.
        WindowLayoutModule.NAME to
            ReactModuleInfo(
                WindowLayoutModule.NAME,
                WindowLayoutModule::class.java.name,
                false, // canOverrideExistingModule
                true, // needsEagerInit
                false, // isCxxModule
                true, // isTurboModule
            ),
    )
  }
}
