#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

/// Posted as the hinge's status changes. `didFold` in the user info is whether it folded or unfolded the device, which
/// moves the window to the other display.
extern NSNotificationName const WindowLayoutHingeDidChangeNotification;

/// Posted with each new layout `reportLayoutOfWindow:` reports, with the layout as `currentLayout` has it for user info.
extern NSNotificationName const WindowLayoutDidChangeNotification;

/// Posted on the main queue each time React Native has mounted a transaction of views.
extern NSNotificationName const WindowLayoutDidMountComponentsNotification;

/// The test id JS gives the marker view it mounts with each layout, followed by the layout's id.
extern NSString *const WindowLayoutMarkerTestIDPrefix;

/// The layout of the app's window as one snapshot: its size, its safe area, where the system puts its vertical bar and,
/// on a foldable, the hinge. JS hears of each through `WindowLayoutModule`; `WindowLayoutController` decides when.
@interface WindowLayout : NSObject

/// Whether the device has a hinge.
@property (class, nonatomic, readonly) BOOL isFoldable;

/// Whether a foldable is open far enough to use its inner display. Always NO on devices without a hinge.
@property (class, nonatomic, readonly) BOOL isUnfolded;

/// `none` on devices without a hinge, then `closed`, `partiallyOpen`, `fullyOpen` or `unknown`.
@property (class, nonatomic, readonly) NSString *hingeStatus;

/// The layout last reported, with its `layoutId` and the current `hingeStatus`, or nil until the window has first laid
/// out. Safe to read from any thread.
@property (class, nonatomic, readonly, nullable) NSDictionary *currentLayout;

/// Starts tracking the hinge of the display hosting `window`, refreshing the window's supported orientations as the
/// device folds and unfolds. A no-op on devices without a hinge and on SDKs before iOS 27.1.
+ (void)observeHingeInWindow:(UIWindow *)window;

/// Reads `window`'s layout and, if it differs from the last, reports it to JS. Returns the layout's id; once JS has
/// rendered it, a view with the test id `WindowLayoutMarkerTestIDPrefix` plus the id is mounted.
+ (NSInteger)reportLayoutOfWindow:(UIWindow *)window;

/// Reports the layout `window` is expected to land in at `size`, as it starts resizing to it: the layout last seen at
/// that size, or failing that the size with the window's current safe area and bars. `reportLayoutOfWindow:` corrects
/// it once the window has landed, if it has to. Returns the layout's id.
+ (NSInteger)reportExpectedLayoutOfWindow:(UIWindow *)window atSize:(CGSize)size;

/// The last layout reported, as React Native's Dimensions hold it (`window` and `screen`, each with its width, height,
/// scale and font scale), or nil until one is. See `WindowLayoutDeviceInfo`.
@property (class, nonatomic, readonly, nullable) NSDictionary *reactNativeDimensions;

/// Called by `WindowLayoutModule` as React Native mounts views; posts `WindowLayoutDidMountComponentsNotification`.
+ (void)reactDidMountComponents;

@end

NS_ASSUME_NONNULL_END
