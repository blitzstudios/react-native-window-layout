#import "WindowLayout.h"

#import <React/RCTSurfacePresenterStub.h>
#import <RNWindowLayoutSpec/RNWindowLayoutSpec.h>

/// `WindowLayout` to JS: each layout as it's reported, and the one last reported on request. It also tells
/// `WindowLayout` as React Native mounts views, which it can only hear of as a TurboModule.
@interface WindowLayoutModule : NativeWindowLayoutSpecBase <NativeWindowLayoutSpec, RCTSurfacePresenterObserver>
@end

@implementation WindowLayoutModule {
  __weak id<RCTSurfacePresenterStub> _surfacePresenter;
}

RCT_EXPORT_MODULE(WindowLayout)

/// Set as JS binds the module; emitting before then throws, and there's nothing to hear it anyway.
- (void)setEventEmitterCallback:(EventEmitterCallbackWrapper *)eventEmitterCallbackWrapper
{
  [super setEventEmitterCallback:eventEmitterCallbackWrapper];
  [[NSNotificationCenter defaultCenter] removeObserver:self name:WindowLayoutDidChangeNotification object:nil];
  [[NSNotificationCenter defaultCenter] addObserver:self
                                           selector:@selector(layoutDidChange:)
                                               name:WindowLayoutDidChangeNotification
                                             object:nil];
}

- (void)invalidate
{
  [[NSNotificationCenter defaultCenter] removeObserver:self];
  [_surfacePresenter removeObserver:self];
}

- (void)layoutDidChange:(NSNotification *)notification
{
  [self emitOnLayoutDidChange:notification.userInfo];
}

- (nullable NSDictionary *)getLayout
{
  return WindowLayout.currentLayout;
}

#pragma mark - Mounting

/// Set by React Native for each instance of the module: at launch and after every reload, each with a new presenter.
- (void)setSurfacePresenter:(id<RCTSurfacePresenterStub>)surfacePresenter
{
  [_surfacePresenter removeObserver:self];
  _surfacePresenter = surfacePresenter;
  [surfacePresenter addObserver:self];
}

- (void)didMountComponentsWithRootTag:(NSInteger)rootTag
{
  [WindowLayout reactDidMountComponents];
}

- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:(const facebook::react::ObjCTurboModule::InitParams &)params
{
  return std::make_shared<facebook::react::NativeWindowLayoutSpecJSI>(params);
}

@end
