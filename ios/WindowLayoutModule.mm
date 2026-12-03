#import "WindowLayout.h"

#import <React/RCTSurfacePresenterStub.h>
#import <RNWindowLayoutSpec/RNWindowLayoutSpec.h>

/// Sends each layout reported to JS and tells `WindowLayout` when React Native mounts views.
@interface WindowLayoutModule : NativeWindowLayoutSpecBase <NativeWindowLayoutSpec, RCTSurfacePresenterObserver>
@end

@implementation WindowLayoutModule {
  __weak id<RCTSurfacePresenterStub> _surfacePresenter;
}

RCT_EXPORT_MODULE(WindowLayout)

/// Set once JS binds the module. Emitting before then throws.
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

/// Set for each instance of the module, at launch and after every reload.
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
