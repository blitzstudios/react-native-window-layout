#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

/// Reports the window's layout to JS once each change finishes, and covers the window while it moves display or a
/// tablet or unfolded foldable turns, until JS has mounted views for the new layout.
///
/// The window's root view controller owns it and forwards `viewWillTransitionToSize:withTransitionCoordinator:` and
/// `viewSafeAreaInsetsDidChange`.
@interface WindowLayoutController : NSObject

/// `contentView` hosts the React Native root view.
- (instancetype)initWithViewController:(UIViewController *)viewController contentView:(UIView *)contentView NS_DESIGNATED_INITIALIZER;
- (instancetype)init NS_UNAVAILABLE;

/// Called on the main queue after each layout report.
@property (nonatomic, copy, nullable) void (^layoutDidReport)(void);

- (void)viewWillTransitionToSize:(CGSize)size withTransitionCoordinator:(id<UIViewControllerTransitionCoordinator>)coordinator;
- (void)viewSafeAreaInsetsDidChange;

@end

NS_ASSUME_NONNULL_END
