# @sleeperhq/react-native-window-layout

The window's layout (its size, safe area, the edge the system puts its bars on and, on a foldable, the hinge) as one
snapshot from native, applied to JS in one render, with layout changes kept covered until JS has mounted views for
them.

React Native hears of each of these separately and on its own schedule: `Dimensions` as the window resizes, the safe
area from `react-native-safe-area-context` a pass later, and nothing at all of the hinge or bar edge. On a foldable
that means a fold renders the new window with the old safe area, then the old fold with the new window, and so on.
Here native reads all of it at once, when a change has finished, and JS lays out once from it.

On iOS a rotation is reported as it starts, as the layout the window was last seen with at the size it's turning to
(kept across launches), then corrected once it has finished if that turns out wrong; the safe area and bars only settle
partway through the turn. A foldable moving display is reported once it has landed. On Android a change is reported
once the window has laid out for it: its size and insets from the window's metrics, and the hinge from Jetpack
WindowManager.

Changes that restructure the layout are covered on both platforms until JS has mounted views for the new one: a
foldable moving display under black, as the display waking would show, and a tablet or unfolded foldable turning under
a snapshot of the window as it was, which then crossfades into the new layout. A phone turning isn't covered.

The package is the only thing that sets React Native's `Dimensions` (window, screen, scale and font scale) and the root
safe area: natively it replaces React Native's `DeviceInfo` module, which then sends no dimensions of its own, and JS
sets `Dimensions` from each layout it applies.

## Install

```sh
yarn add @sleeperhq/react-native-window-layout
cd ios && bundle exec pod install
```

Requires the New Architecture: the module is a TurboModule, and hears of React Native mounting views as one.

## iOS setup

The window's root view controller owns a `WindowLayoutController` and forwards it two callbacks. Import the headers in
the app's bridging header:

```objc
#import <RNWindowLayout/WindowLayout.h>
#import <RNWindowLayout/WindowLayoutController.h>
#import <RNWindowLayout/WindowLayoutDeviceInfo.h>
```

```swift
final class RootViewController: UIViewController {
  private var layoutController: WindowLayoutController?

  override func viewDidLoad() {
    super.viewDidLoad()
    // ... add the React Native root view controller as a child ...
    layoutController = WindowLayoutController(viewController: self, contentView: content.view)
    layoutController?.layoutDidReport = { [weak self] in /* decide the status bar, say */ }
  }

  override func viewWillTransition(to size: CGSize, with coordinator: UIViewControllerTransitionCoordinator) {
    super.viewWillTransition(to: size, with: coordinator)
    layoutController?.viewWillTransition(to: size, with: coordinator)
  }

  override func viewSafeAreaInsetsDidChange() {
    super.viewSafeAreaInsetsDidChange()
    layoutController?.viewSafeAreaInsetsDidChange()
  }
}
```

And once the window is made, start tracking the hinge:

```swift
WindowLayout.observeHinge(in: window)
```

`WindowLayout.isUnfolded` and `WindowLayout.hingeStatus` are there for the app's own native decisions, such as
`supportedInterfaceOrientations`.

Replace React Native's `DeviceInfo` with `WindowLayoutDeviceInfo` from the React Native delegate. The turbo module
manager delegate protocol is in an Objective-C++ header Swift can't import, so its two methods are implemented by
selector:

```swift
@objc(getModuleClassFromName:)
func moduleClass(fromName name: UnsafePointer<CChar>) -> AnyClass? {
  String(cString: name) == "DeviceInfo" ? WindowLayoutDeviceInfo.self : nil
}

@objc(getModuleInstanceFromClass:)
func moduleInstance(fromClass moduleClass: AnyClass) -> AnyObject? {
  moduleClass == WindowLayoutDeviceInfo.self ? WindowLayoutDeviceInfo.makeModule() : nil
}
```

## Android setup

Autolinking adds `WindowLayoutPackage`, which tracks the current activity's window and replaces React Native's
`DeviceInfo` with its own. Two React Native fixes are needed for that replacement, until they're upstream: React
Native's root view casts `DeviceInfo` to its own class, and creates its own module even when another replaces it, which
then sends dimensions alongside. Both are in `patches/react-native-0.85-android-deviceinfo-override.patch`, a patch to
the `react-native` package, and need React Native's Android code built from source.

## JS setup

Mount the safe area provider and the marker once, at the root:

```tsx
import { WindowLayoutMarker, WindowLayoutSafeAreaProvider } from '@sleeperhq/react-native-window-layout';

<WindowLayoutSafeAreaProvider>
  <WindowLayoutMarker />
  <App />
</WindowLayoutSafeAreaProvider>;
```

`WindowLayoutSafeAreaProvider` provides `react-native-safe-area-context`'s insets and frame from the layout, without
its native provider, so `useSafeAreaInsets()` changes in the same render as the window. Where the native module isn't
there it falls back to a `SafeAreaProvider`. Use `WindowLayoutSafeArea` inside other full-window `SafeAreaProvider`s.

`WindowLayoutMarker` is an empty view for each layout applied. Native uncovers a window that moved display or turned
once it's mounted, which is when everything rendered for that layout is too.

## Reading the layout

```ts
const layout = useWindowLayout(); // WindowLayout | null
const isUnfolded = useWindowLayoutSelector((layout) => layout?.isUnfolded ?? false);

getWindowLayout(); // outside React
subscribeToWindowLayout(() => {});
```

`Dimensions` is kept in step with the layout, so code that still reads it sees the same window.

## Developing alongside an app

Link a checkout with `portal:` (`"@sleeperhq/react-native-window-layout": "portal:../react-native-window-layout"`).
The checkout's own install is only for its typecheck; the app has to resolve `react`, `react-native` and
`react-native-safe-area-context` from its own `node_modules` (Metro's `blockList`, Jest's `moduleNameMapper`).

## Releasing

Bump the version and run `npx gitpkg publish`, which pushes the tag `react-native-window-layout-v<version>-gitpkg`.
