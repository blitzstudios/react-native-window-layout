# @sleeperhq/react-native-window-layout

Reads the window's size, safe area, vertical bar edge and hinge natively at one moment, once a change has finished.
JS applies them in one render.

React Native reports each of these separately. `Dimensions` updates as the window resizes. The safe area arrives a
pass later. Nothing reports the hinge or bar edge. On a foldable, one fold first renders the new window with the old
safe area. The safe area catches up a render later. With this package JS lays out once per change.

## How it reports

- iOS reports a rotation as it starts. It uses the layout last seen at the size the window is turning to. When the
  turn finishes it corrects that layout if needed. A foldable moving display is reported once the window lands.
- Android reports each change once the window has laid out. It reads the window metrics and Jetpack WindowManager's
  fold.
- A foldable moving display is covered in black until JS has mounted the new layout. A tablet or unfolded foldable
  turning is covered by a snapshot that crossfades into the new layout. Phones aren't covered.
- The package is the only source of React Native's `Dimensions` and the root safe area. It drops the
  `didUpdateDimensions` events React Native sends from its own measurements and sends the event from each layout
  instead. `Dimensions` and libraries that listen for the event update in the same pass as the layout. This depends on
  how React Native wires `Dimensions` to that event. The package warns in development if the wiring changes.

## Install

```sh
yarn add @sleeperhq/react-native-window-layout
cd ios && bundle exec pod install
```

Requires the New Architecture.

## iOS setup

The window's root view controller owns a `WindowLayoutController` and forwards it two callbacks. Import the headers in
the app's bridging header.

```objc
#import <RNWindowLayout/WindowLayout.h>
#import <RNWindowLayout/WindowLayoutController.h>
```

```swift
final class RootViewController: UIViewController {
  private var layoutController: WindowLayoutController?

  override func viewDidLoad() {
    super.viewDidLoad()
    // Add the React Native root view controller as a child.
    layoutController = WindowLayoutController(viewController: self, contentView: content.view)
    layoutController?.layoutDidReport = { [weak self] in self?.setNeedsStatusBarAppearanceUpdate() }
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

Start tracking the hinge once the window exists.

```swift
WindowLayout.observeHinge(in: window)
```

`WindowLayout.isUnfolded` and `WindowLayout.hingeStatus` are available for native decisions such as
`supportedInterfaceOrientations`.

## Android setup

Autolinking adds `WindowLayoutPackage`. There's nothing else to set up.

## JS setup

Mount the safe area provider and the marker once, at the root.

```tsx
import { WindowLayout } from '@sleeperhq/react-native-window-layout';

<WindowLayout.SafeAreaProvider>
  <WindowLayout.Marker />
  <App />
</WindowLayout.SafeAreaProvider>;
```

`WindowLayout.SafeAreaProvider` provides `react-native-safe-area-context`'s insets and frame from the layout.
`useSafeAreaInsets()` changes in the same render as the window. Without the native module it's
`react-native-safe-area-context`'s own `SafeAreaProvider`.

`WindowLayout.Marker` is an empty view for the layout last applied. Native keeps a window covered until it's mounted.

## Reading the layout

```ts
const layout = useWindowLayout();
const isUnfolded = useWindowLayoutSelector((layout) => layout.isUnfolded);

getWindowLayout(); // outside React
subscribeToWindowLayout(() => {});
```

There's always a layout. Before native reports one, it's the launch layout, with id 0. The launch layout comes from
React Native's launch window and safe area. Tests without the native module only ever see that one.

## Releasing

Bump the version and run `npx gitpkg publish`. It pushes the tag `react-native-window-layout-v<version>-gitpkg`.
