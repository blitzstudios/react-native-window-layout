#import "WindowLayoutController.h"

#import "WindowLayout.h"

/// How long a fold waits for the window to move display before it's reported on its own.
static const NSTimeInterval kFoldReportTimeout = 0.5;
/// How long the cover waits for JS to render before coming off regardless, as when JS is reloading.
static const NSTimeInterval kCoverTimeout = 2;
static const NSTimeInterval kCoverFadeDuration = 0.2;
/// The marker sits just inside the React Native root, so the search for it stops a few levels down.
static const NSInteger kMarkerSearchDepth = 10;

@implementation WindowLayoutController {
  __weak UIViewController *_viewController;
  __weak UIView *_contentView;

  BOOL _isResizing;
  BOOL _isReportScheduled;
  /// From the hinge folding or unfolding the device until the window moves to the other display. Nothing is reported
  /// in between: the fold and the window it belongs with arrive together.
  dispatch_block_t _pendingFoldReport;

  /// Black moving display, as iOS shows the display waking; turning, a snapshot of the screen as it was.
  UIView *_cover;
  /// The layout whose views have to be mounted before the cover comes off: the latest reported while it's up.
  NSInteger _coveredLayoutId;
  dispatch_block_t _coverFallback;
  BOOL _isUncovering;
}

- (instancetype)initWithViewController:(UIViewController *)viewController contentView:(UIView *)contentView
{
  if (self = [super init]) {
    _viewController = viewController;
    _contentView = contentView;

    _cover = [UIView new];
    _cover.backgroundColor = UIColor.blackColor;
    _cover.userInteractionEnabled = NO;
    _cover.autoresizingMask = UIViewAutoresizingFlexibleWidth | UIViewAutoresizingFlexibleHeight;

    NSNotificationCenter *center = NSNotificationCenter.defaultCenter;
    [center addObserver:self selector:@selector(hingeDidChange:) name:WindowLayoutHingeDidChangeNotification object:nil];
    [center addObserver:self selector:@selector(didMountComponents) name:WindowLayoutDidMountComponentsNotification object:nil];
    // The font scale React Native renders at comes with the layout, so a change to the text size is reported as one.
    [center addObserver:self selector:@selector(reportLayoutSoon) name:UIContentSizeCategoryDidChangeNotification object:nil];
#if defined(__IPHONE_27_1) && __IPHONE_OS_VERSION_MAX_ALLOWED >= __IPHONE_27_1
    if (@available(iOS 27.1, *)) {
      __weak WindowLayoutController *weakSelf = self;
      [viewController registerForTraitChanges:UITraitCollection.systemTraitsAffectingVerticalBarEdge
                                  withHandler:^(id<UITraitEnvironment> environment, UITraitCollection *previous) {
                                    [weakSelf reportLayoutSoon];
                                  }];
    }
#endif
  }
  return self;
}

- (void)dealloc
{
  [NSNotificationCenter.defaultCenter removeObserver:self];
  if (_pendingFoldReport) {
    dispatch_block_cancel(_pendingFoldReport);
  }
  if (_coverFallback) {
    dispatch_block_cancel(_coverFallback);
  }
}

#pragma mark - Reporting

- (void)viewWillTransitionToSize:(CGSize)size withTransitionCoordinator:(id<UIViewControllerTransitionCoordinator>)coordinator
{
  CGSize currentSize = _viewController.view.bounds.size;
  BOOL isRotation = CGSizeEqualToSize(size, CGSizeMake(currentSize.height, currentSize.width));
  // A foldable moving display, where the size it's given passes through values that aren't final.
  BOOL isDisplayMove = WindowLayout.isFoldable && !isRotation && !CGSizeEqualToSize(size, currentSize);
  if (isDisplayMove) {
    [self coverShowing:nil];
  } else if (isRotation && (WindowLayout.isUnfolded || UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad)) {
    // Turning a tablet or an unfolded foldable changes the layout's structure, not just its size.
    [self coverShowing:[_contentView snapshotViewAfterScreenUpdates:NO]];
  }

  _isResizing = YES;
  [self cancelPendingFoldReport];
  // The safe area and bars only settle as the window turns, after the size; reported as expected, JS lays the new
  // layout out alongside the turn rather than after it.
  if (!isDisplayMove && !CGSizeEqualToSize(size, currentSize)) {
    [self reportExpectedLayoutAtSize:size];
  }

  __weak WindowLayoutController *weakSelf = self;
  [coordinator animateAlongsideTransition:nil
                               completion:^(id<UIViewControllerTransitionCoordinatorContext> context) {
                                 WindowLayoutController *strongSelf = weakSelf;
                                 if (!strongSelf) {
                                   return;
                                 }
                                 strongSelf->_isResizing = NO;
                                 [strongSelf reportLayout];
                               }];
}

- (void)viewSafeAreaInsetsDidChange
{
  [self reportLayoutSoon];
}

- (void)hingeDidChange:(NSNotification *)notification
{
  if (![notification.userInfo[@"didFold"] boolValue]) {
    [self reportLayoutSoon];
    return;
  }

  // The window moves display straight after the hinge reports the fold. If it doesn't, as when the app is in the
  // background, the fold is reported on its own.
  [self cancelPendingFoldReport];
  __weak WindowLayoutController *weakSelf = self;
  dispatch_block_t report = dispatch_block_create(0, ^{
    WindowLayoutController *strongSelf = weakSelf;
    if (!strongSelf) {
      return;
    }
    strongSelf->_pendingFoldReport = nil;
    [strongSelf reportLayout];
  });
  _pendingFoldReport = report;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(kFoldReportTimeout * NSEC_PER_SEC)), dispatch_get_main_queue(), report);
}

- (void)cancelPendingFoldReport
{
  if (_pendingFoldReport) {
    dispatch_block_cancel(_pendingFoldReport);
    _pendingFoldReport = nil;
  }
}

/// Several changes land in one pass (the safe area and the bar edge move together), so they're reported together.
- (void)reportLayoutSoon
{
  if (_isResizing || _pendingFoldReport || _isReportScheduled) {
    return;
  }
  _isReportScheduled = YES;
  __weak WindowLayoutController *weakSelf = self;
  dispatch_async(dispatch_get_main_queue(), ^{
    WindowLayoutController *strongSelf = weakSelf;
    if (!strongSelf) {
      return;
    }
    strongSelf->_isReportScheduled = NO;
    if (!strongSelf->_isResizing && !strongSelf->_pendingFoldReport) {
      [strongSelf reportLayout];
    }
  });
}

- (void)reportLayout
{
  UIWindow *window = _viewController.view.window;
  if (!window) {
    return;
  }
  NSInteger layoutId = [WindowLayout reportLayoutOfWindow:window];
  [self didReportLayoutId:layoutId];
  if (self.layoutDidReport) {
    self.layoutDidReport();
  }
}

/// Not passed on through `layoutDidReport`: the view's traits are still those of the layout it's leaving.
- (void)reportExpectedLayoutAtSize:(CGSize)size
{
  UIWindow *window = _viewController.view.window;
  if (!window) {
    return;
  }
  NSInteger layoutId = [WindowLayout reportExpectedLayoutOfWindow:window atSize:size];
  [self didReportLayoutId:layoutId];
}

- (void)didReportLayoutId:(NSInteger)layoutId
{
  if (_cover.superview) {
    _coveredLayoutId = layoutId;
    [self scheduleCoverFallback];
    // A layout that hasn't changed is already mounted, and no further mount is coming for it.
    [self didMountComponents];
  }
}

#pragma mark - Cover

/// `snapshot` keeps the size it was taken at, centered, so it turns with the window rather than stretching to it.
- (void)coverShowing:(nullable UIView *)snapshot
{
  UIView *view = _viewController.view;
  if (!view || UIApplication.sharedApplication.applicationState == UIApplicationStateBackground) {
    return;
  }
  _isUncovering = NO;
  [_cover.layer removeAllAnimations];
  [_cover.subviews makeObjectsPerformSelector:@selector(removeFromSuperview)];
  _cover.alpha = 1;
  _cover.frame = view.bounds;
  if (snapshot) {
    snapshot.center = CGPointMake(CGRectGetMidX(view.bounds), CGRectGetMidY(view.bounds));
    snapshot.autoresizingMask = UIViewAutoresizingFlexibleLeftMargin | UIViewAutoresizingFlexibleRightMargin |
        UIViewAutoresizingFlexibleTopMargin | UIViewAutoresizingFlexibleBottomMargin;
    [_cover addSubview:snapshot];
  }
  [view addSubview:_cover];
  _coveredLayoutId = 0;
  [self scheduleCoverFallback];
}

- (void)didMountComponents
{
  // An expected layout can be mounted before the window has finished turning, and before it's known to be right.
  if (_cover.superview && !_isResizing && _coveredLayoutId != 0 && [self isLayoutMounted:_coveredLayoutId]) {
    [self uncover];
  }
}

/// Whether the views JS rendered for `layoutId` are mounted, going by the marker view mounted in the same transaction.
- (BOOL)isLayoutMounted:(NSInteger)layoutId
{
  UIView *contentView = _contentView;
  if (!contentView) {
    return NO;
  }
  NSString *identifier = [NSString stringWithFormat:@"%@%ld", WindowLayoutMarkerTestIDPrefix, (long)layoutId];
  NSArray<UIView *> *level = @[ contentView ];
  for (NSInteger depth = 0; depth < kMarkerSearchDepth && level.count > 0; depth++) {
    NSMutableArray<UIView *> *next = [NSMutableArray new];
    for (UIView *view in level) {
      if ([view.accessibilityIdentifier isEqualToString:identifier]) {
        return YES;
      }
      [next addObjectsFromArray:view.subviews];
    }
    level = next;
  }
  return NO;
}

- (void)scheduleCoverFallback
{
  if (_coverFallback) {
    dispatch_block_cancel(_coverFallback);
  }
  __weak WindowLayoutController *weakSelf = self;
  dispatch_block_t fallback = dispatch_block_create(0, ^{
    [weakSelf uncover];
  });
  _coverFallback = fallback;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(kCoverTimeout * NSEC_PER_SEC)), dispatch_get_main_queue(), fallback);
}

- (void)uncover
{
  if (_coverFallback) {
    dispatch_block_cancel(_coverFallback);
    _coverFallback = nil;
  }
  _coveredLayoutId = 0;
  _isUncovering = YES;
  UIView *cover = _cover;
  __weak WindowLayoutController *weakSelf = self;
  [UIView animateWithDuration:kCoverFadeDuration
      animations:^{
        cover.alpha = 0;
      }
      completion:^(BOOL finished) {
        WindowLayoutController *strongSelf = weakSelf;
        // A layout change that began during the fade put the cover back up.
        if (strongSelf && strongSelf->_isUncovering) {
          strongSelf->_isUncovering = NO;
          [cover removeFromSuperview];
          [cover.subviews makeObjectsPerformSelector:@selector(removeFromSuperview)];
        }
      }];
}

@end
