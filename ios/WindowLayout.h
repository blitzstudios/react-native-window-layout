#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

/// Posted as the hinge's status changes. The user info's `didFold` is whether the device folded or unfolded.
extern NSNotificationName const WindowLayoutHingeDidChangeNotification;

/// Posted with each new layout reported, with `currentLayout` as the user info.
extern NSNotificationName const WindowLayoutDidChangeNotification;

/// Posted on the main queue each time React Native mounts a transaction of views.
extern NSNotificationName const WindowLayoutDidMountComponentsNotification;

/// The start of the test id JS gives each layout's marker view. The test id ends with the layout's id.
extern NSString *const WindowLayoutMarkerTestIDPrefix;

/// The app window's size, safe area, vertical bar edge and hinge, reported to JS together.
@interface WindowLayout : NSObject

@property (class, nonatomic, readonly) BOOL isFoldable;

/// Whether the inner display is in use. Always NO without a hinge.
@property (class, nonatomic, readonly) BOOL isUnfolded;

/// `none` without a hinge, otherwise `closed`, `partiallyOpen`, `fullyOpen` or `unknown`.
@property (class, nonatomic, readonly) NSString *hingeStatus;

/// The layout last reported, with its `layoutId` and the current `hingeStatus`, or nil before the window first lays
/// out. Safe to read from any thread.
@property (class, nonatomic, readonly, nullable) NSDictionary *currentLayout;

/// Tracks the hinge of the display hosting `window` and updates the window's supported orientations as the device
/// folds and unfolds. Does nothing without a hinge or before iOS 27.1.
+ (void)observeHingeInWindow:(UIWindow *)window;

/// Reports `window`'s layout if it differs from the last one and returns its id.
+ (NSInteger)reportLayoutOfWindow:(UIWindow *)window;

/// Reports the layout `window` will likely have at `size` and returns its id. That's the layout last seen at `size`, or
/// the window's current safe area and bars at that size.
+ (NSInteger)reportExpectedLayoutOfWindow:(UIWindow *)window atSize:(CGSize)size;

+ (void)reactDidMountComponents;

@end

NS_ASSUME_NONNULL_END
