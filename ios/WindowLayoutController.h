#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

/// Decides when the window's layout is reported to JS, and hides layout changes until JS has mounted views for them.
///
/// While the window resizes, its safe area and traits pass through values that aren't final, so the layout is reported
/// once a change has finished, with changes that land together reported together. On a foldable, the fold and the move
/// to the other display it causes are reported as one.
///
/// Moving display, or turning an unfolded foldable, the window is covered until the views JS renders for the new layout
/// are mounted; until then React Native lays the views it has, built for the old layout, out at the new size.
///
/// Owned by the window's root view controller, which forwards it `viewWillTransitionToSize:withTransitionCoordinator:`
/// and `viewSafeAreaInsetsDidChange`.
@interface WindowLayoutController : NSObject

/// `contentView` hosts the React Native root view.
- (instancetype)initWithViewController:(UIViewController *)viewController contentView:(UIView *)contentView NS_DESIGNATED_INITIALIZER;
- (instancetype)init NS_UNAVAILABLE;

/// Called on the main queue after each report of the layout, as when the root view controller has to decide its status
/// bar from it.
@property (nonatomic, copy, nullable) void (^layoutDidReport)(void);

- (void)viewWillTransitionToSize:(CGSize)size withTransitionCoordinator:(id<UIViewControllerTransitionCoordinator>)coordinator;
- (void)viewSafeAreaInsetsDidChange;

@end

NS_ASSUME_NONNULL_END
