#import "WindowLayout.h"

#import <React/RCTUtils.h>

NSNotificationName const WindowLayoutHingeDidChangeNotification = @"WindowLayoutHingeDidChangeNotification";
NSNotificationName const WindowLayoutDidChangeNotification = @"WindowLayoutDidChangeNotification";
NSNotificationName const WindowLayoutDidMountComponentsNotification = @"WindowLayoutDidMountComponentsNotification";
NSString *const WindowLayoutMarkerTestIDPrefix = @"window-layout-";

static NSString *currentHingeStatus = @"none";
/// The last layout reported, without its id or hinge status.
static NSDictionary *reportedLayout = nil;
static NSInteger reportedLayoutId = 0;

@implementation WindowLayout

+ (BOOL)isFoldable
{
  return ![self.hingeStatus isEqualToString:@"none"];
}

+ (BOOL)isUnfolded
{
  NSString *hingeStatus = self.hingeStatus;
  return [hingeStatus isEqualToString:@"partiallyOpen"] || [hingeStatus isEqualToString:@"fullyOpen"];
}

+ (NSString *)hingeStatus
{
  @synchronized(self) {
    return currentHingeStatus;
  }
}

+ (nullable NSDictionary *)currentLayout
{
  @synchronized(self) {
    if (!reportedLayout) {
      return nil;
    }
    NSMutableDictionary *layout = [reportedLayout mutableCopy];
    layout[@"hingeStatus"] = currentHingeStatus;
    layout[@"layoutId"] = @(reportedLayoutId);
    return layout;
  }
}

+ (void)observeHingeInWindow:(UIWindow *)window
{
#if defined(__IPHONE_27_1) && __IPHONE_OS_VERSION_MAX_ALLOWED >= __IPHONE_27_1
  if (@available(iOS 27.1, *)) {
    __weak UIWindow *weakWindow = window;
    UIHingeInteraction *interaction = [[UIHingeInteraction alloc] initWithUpdateHandler:^(UIHingeInteraction *hingeInteraction, UIHingeInteractionUpdate *update) {
      // Updates stream in as the hinge moves.
      NSString *hingeStatus = [self nameForHinge:update.hinge];
      if ([hingeStatus isEqualToString:self.hingeStatus]) {
        return;
      }

      BOOL wasUnfolded = self.isUnfolded;
      @synchronized(self) {
        currentHingeStatus = hingeStatus;
      }
      BOOL didFold = self.isUnfolded != wasUnfolded;
      if (didFold) {
        UIViewController *rootViewController = weakWindow.rootViewController;
        [rootViewController setNeedsUpdateOfSupportedInterfaceOrientations];
        // Without a geometry request the window keeps its orientation until the device next rotates.
        UIWindowSceneGeometryPreferencesIOS *preferences = [[UIWindowSceneGeometryPreferencesIOS alloc]
            initWithInterfaceOrientations:rootViewController.supportedInterfaceOrientations];
        [weakWindow.windowScene requestGeometryUpdateWithPreferences:preferences errorHandler:nil];
      }
      [[NSNotificationCenter defaultCenter] postNotificationName:WindowLayoutHingeDidChangeNotification
                                                          object:nil
                                                        userInfo:@{@"didFold" : @(didFold)}];
    }];
    [window addInteraction:interaction];
  }
#endif
}

#if defined(__IPHONE_27_1) && __IPHONE_OS_VERSION_MAX_ALLOWED >= __IPHONE_27_1
+ (NSString *)nameForHinge:(UIHinge *)hinge API_AVAILABLE(ios(27.1))
{
  if (hinge == nil) {
    return @"none";
  }

  switch (hinge.status) {
    case UIHingeStatusClosed:
      return @"closed";
    case UIHingeStatusPartiallyOpen:
      return @"partiallyOpen";
    case UIHingeStatusFullyOpen:
      return @"fullyOpen";
    default:
      return @"unknown";
  }
}
#endif

/// The physical edge, resolved against the layout direction.
+ (nullable NSString *)nameForVerticalBarEdgeInTraits:(UITraitCollection *)traits
{
#if defined(__IPHONE_27_1) && __IPHONE_OS_VERSION_MAX_ALLOWED >= __IPHONE_27_1
  if (@available(iOS 27.1, *)) {
    BOOL isRightToLeft = traits.layoutDirection == UITraitEnvironmentLayoutDirectionRightToLeft;
    switch (traits.verticalBarEdge) {
      case UIVerticalBarEdgeLeading:
        return isRightToLeft ? @"right" : @"left";
      case UIVerticalBarEdgeTrailing:
        return isRightToLeft ? @"left" : @"right";
      default:
        return nil;
    }
  }
#endif
  return nil;
}

/// Holds whether the device is unfolded, not its hinge status. The hinge status doesn't change the layout.
+ (NSDictionary *)layoutWithSize:(CGSize)size insets:(UIEdgeInsets)insets verticalBarEdge:(nullable NSString *)verticalBarEdge
{
  return @{
    @"isUnfolded" : @(self.isUnfolded),
    @"verticalBarEdge" : verticalBarEdge ?: [NSNull null],
    @"windowSize" : @{@"width" : @(size.width), @"height" : @(size.height)},
    @"safeAreaInsets" : @{@"top" : @(insets.top), @"right" : @(insets.right), @"bottom" : @(insets.bottom), @"left" : @(insets.left)},
  };
}

static CGSize sizeFromDictionary(NSDictionary *size)
{
  return CGSizeMake([size[@"width"] doubleValue], [size[@"height"] doubleValue]);
}

/// Adds the screen, scale, font scale and whether the device folds. The hinge's first update can change whether it folds
/// after launch. For a turn it transposes the screen of the layout being turned from. The screen's bounds may or may not
/// have turned yet when the turn starts.
+ (NSDictionary *)layout:(NSDictionary *)layout withDisplayMetricsOfWindow:(UIWindow *)window atSize:(CGSize)size
{
  UIScreen *screen = window.windowScene.screen ?: UIScreen.mainScreen;
  CGSize screenSize = screen.bounds.size;
  CGSize windowSize = window.bounds.size;
  if (!CGSizeEqualToSize(size, windowSize) && CGSizeEqualToSize(size, CGSizeMake(windowSize.height, windowSize.width))) {
    NSDictionary *turningFrom;
    @synchronized(self) {
      turningFrom = reportedLayout;
    }
    if (turningFrom && CGSizeEqualToSize(sizeFromDictionary(turningFrom[@"windowSize"]), windowSize)) {
      CGSize turningFromScreen = sizeFromDictionary(turningFrom[@"screenSize"]);
      screenSize = CGSizeMake(turningFromScreen.height, turningFromScreen.width);
    }
  }
  CGFloat fontScale = RCTFontSizeMultiplier();
  NSMutableDictionary *withMetrics = [layout mutableCopy];
  withMetrics[@"screenSize"] = @{@"width" : @(screenSize.width), @"height" : @(screenSize.height)};
  withMetrics[@"scale"] = @(screen.scale);
  withMetrics[@"fontScale"] = @(fontScale > 0 ? fontScale : 1);
  withMetrics[@"isFoldable"] = @(self.isFoldable);
  return withMetrics;
}

#pragma mark - Observed layouts

static NSString *const kObservedLayoutsDefaultsKey = @"RNWindowLayoutObservedLayouts";
static NSMutableDictionary<NSString *, NSDictionary *> *observedLayouts = nil;

/// The layout last seen at each window size. A rotation to that size lands in it. Kept across launches.
+ (NSMutableDictionary<NSString *, NSDictionary *> *)observedLayouts
{
  if (!observedLayouts) {
    NSDictionary *stored = [NSUserDefaults.standardUserDefaults dictionaryForKey:kObservedLayoutsDefaultsKey];
    observedLayouts = stored ? [stored mutableCopy] : [NSMutableDictionary new];
  }
  return observedLayouts;
}

+ (NSString *)observedLayoutKeyForSize:(CGSize)size
{
  return [NSString stringWithFormat:@"%gx%g-%@", size.width, size.height, self.isUnfolded ? @"unfolded" : @"folded"];
}

+ (void)observeLayout:(NSDictionary *)layout atSize:(CGSize)size
{
  // Property lists can't hold the null bar edge.
  NSMutableDictionary *storable = [layout mutableCopy];
  if (storable[@"verticalBarEdge"] == [NSNull null]) {
    [storable removeObjectForKey:@"verticalBarEdge"];
  }
  NSString *key = [self observedLayoutKeyForSize:size];
  if ([self.observedLayouts[key] isEqualToDictionary:storable]) {
    return;
  }
  self.observedLayouts[key] = storable;
  [NSUserDefaults.standardUserDefaults setObject:self.observedLayouts forKey:kObservedLayoutsDefaultsKey];
}

+ (nullable NSDictionary *)observedLayoutAtSize:(CGSize)size
{
  NSDictionary *stored = self.observedLayouts[[self observedLayoutKeyForSize:size]];
  if (!stored) {
    return nil;
  }
  NSMutableDictionary *layout = [stored mutableCopy];
  layout[@"verticalBarEdge"] = stored[@"verticalBarEdge"] ?: [NSNull null];
  return layout;
}

#pragma mark - Reporting

+ (NSInteger)reportLayoutOfWindow:(UIWindow *)window
{
  UIView *view = window.rootViewController.view ?: window;
  CGSize size = view.bounds.size;
  NSDictionary *layout = [self layoutWithSize:size
                                       insets:view.safeAreaInsets
                              verticalBarEdge:[self nameForVerticalBarEdgeInTraits:view.traitCollection]];
  [self observeLayout:layout atSize:size];
  return [self reportLayout:[self layout:layout withDisplayMetricsOfWindow:window atSize:size]];
}

+ (NSInteger)reportExpectedLayoutOfWindow:(UIWindow *)window atSize:(CGSize)size
{
  NSDictionary *layout = [self observedLayoutAtSize:size];
  if (!layout) {
    UIView *view = window.rootViewController.view ?: window;
    layout = [self layoutWithSize:size
                           insets:view.safeAreaInsets
                  verticalBarEdge:[self nameForVerticalBarEdgeInTraits:view.traitCollection]];
  }
  return [self reportLayout:[self layout:layout withDisplayMetricsOfWindow:window atSize:size]];
}

+ (NSInteger)reportLayout:(NSDictionary *)layout
{
  NSInteger layoutId;
  @synchronized(self) {
    if ([layout isEqualToDictionary:reportedLayout]) {
      return reportedLayoutId;
    }
    reportedLayout = layout;
    layoutId = ++reportedLayoutId;
  }
  [[NSNotificationCenter defaultCenter] postNotificationName:WindowLayoutDidChangeNotification object:nil userInfo:self.currentLayout];
  return layoutId;
}

+ (void)reactDidMountComponents
{
  [[NSNotificationCenter defaultCenter] postNotificationName:WindowLayoutDidMountComponentsNotification object:nil];
}

@end
