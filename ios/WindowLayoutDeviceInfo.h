#import <React/RCTDeviceInfo.h>

NS_ASSUME_NONNULL_BEGIN

/// React Native's `DeviceInfo` with its dimensions taken from `WindowLayout`: the constants JS starts with come from
/// the layout reported when it loads, and it never sends dimensions of its own, which it would at its own moments and
/// from values the window only passes through. JS sets `Dimensions` from each layout it applies instead.
///
/// The app hands it to React Native as the `DeviceInfo` module, from its `RCTReactNativeFactoryDelegate`:
/// `getModuleClassFromName:` returns `WindowLayoutDeviceInfo.class` for `DeviceInfo`, and `getModuleInstanceFromClass:`
/// returns `+deviceInfo` for that class.
@interface WindowLayoutDeviceInfo : RCTDeviceInfo

+ (instancetype)deviceInfo NS_SWIFT_NAME(makeModule());

@end

NS_ASSUME_NONNULL_END
