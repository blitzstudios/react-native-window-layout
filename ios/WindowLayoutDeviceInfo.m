#import "WindowLayoutDeviceInfo.h"

#import "WindowLayout.h"

@implementation WindowLayoutDeviceInfo

+ (instancetype)deviceInfo
{
  // Until a layout has been reported, React Native's own dimensions.
  return [[self alloc] initWithDimensionsProvider:^NSDictionary * {
    return WindowLayout.reactNativeDimensions;
  }];
}

// RCTDeviceInfo observes these to send `didUpdateDimensions`. Its frame observer still posts
// RCTWindowFrameDidChangeNotification for the rest of React Native.
- (void)interfaceFrameDidChange
{
}

- (void)interfaceOrientationDidChange
{
}

- (void)didReceiveNewContentSizeMultiplier
{
}

@end
