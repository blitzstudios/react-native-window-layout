import { AppState, Dimensions } from 'react-native';
import { initialWindowMetrics } from 'react-native-safe-area-context';

import NativeWindowLayout, { type NativeLayout } from './specs/NativeWindowLayout';

export type HingeStatus = 'none' | 'unknown' | 'closed' | 'partiallyOpen' | 'fullyOpen';
export type VerticalBarEdge = 'left' | 'right';
export type WindowSize = { width: number; height: number };
export type WindowInsets = { top: number; right: number; bottom: number; left: number };

/**
 * The window as one snapshot: its size, its safe area, where the system puts its bars and, on a foldable, the hinge,
 * all read natively at the same moment once a change to any of them has finished. A layout built from these never
 * mixes a new window with an old fold or an old safe area, as one built from each as it arrives would.
 */
export type WindowLayout = {
  id: number;
  hingeStatus: HingeStatus;
  isFoldable: boolean;
  /** Open far enough to use a foldable's inner display. Always false on devices without a hinge. */
  isUnfolded: boolean;
  window: WindowSize;
  /** The side of the window where the system places its bars, or null while they run along the top and bottom. */
  verticalBarEdge: VerticalBarEdge | null;
  insets: WindowInsets;
  /** The screen the window is on, in the window's orientation. */
  screen: WindowSize;
  scale: number;
  fontScale: number;
};

/**
 * Until native has reported a layout, and where there's no native module, as in tests: React Native's window and the
 * safe area at launch, without a hinge or bars. Its id is 0, so nothing waits for it to be mounted.
 */
function launchLayout(): WindowLayout {
  const window = Dimensions.get('window');
  const screen = Dimensions.get('screen');
  const insets = initialWindowMetrics?.insets;
  return {
    id: 0,
    hingeStatus: 'none',
    isFoldable: false,
    isUnfolded: false,
    window: { width: window.width, height: window.height },
    verticalBarEdge: null,
    insets: { top: insets?.top ?? 0, right: insets?.right ?? 0, bottom: insets?.bottom ?? 0, left: insets?.left ?? 0 },
    screen: { width: screen.width, height: screen.height },
    scale: window.scale,
    fontScale: window.fontScale,
  };
}

let currentLayout: WindowLayout = launchLayout();
/** The id of the layout last applied, including one that changes nothing and so doesn't replace `currentLayout`. */
let appliedLayoutId = 0;
const listeners = new Set<() => void>();

/** The layout last applied, or the launch layout until native has reported one. */
export function getWindowLayout() {
  return currentLayout;
}

/** See `WindowLayoutMarker`. */
export function getAppliedLayoutId() {
  return appliedLayoutId;
}

/** Calls `listener` as a layout is applied, including one that changes nothing but its id. Returns an unsubscribe. */
export function subscribeToWindowLayout(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

function toWindowLayout(layout: NativeLayout): WindowLayout {
  const hingeStatus = layout.hingeStatus as HingeStatus;
  return {
    id: layout.layoutId,
    hingeStatus,
    isFoldable: hingeStatus !== 'none',
    isUnfolded: layout.isUnfolded,
    window: layout.windowSize,
    verticalBarEdge: layout.verticalBarEdge as VerticalBarEdge | null,
    insets: layout.safeAreaInsets,
    screen: layout.screenSize,
    scale: layout.scale,
    fontScale: layout.fontScale,
  };
}

function isSameLayout(a: WindowLayout, b: WindowLayout) {
  return (
    a.isFoldable === b.isFoldable &&
    a.isUnfolded === b.isUnfolded &&
    a.window.width === b.window.width &&
    a.window.height === b.window.height &&
    a.verticalBarEdge === b.verticalBarEdge &&
    a.insets.top === b.insets.top &&
    a.insets.right === b.insets.right &&
    a.insets.bottom === b.insets.bottom &&
    a.insets.left === b.insets.left &&
    a.screen.width === b.screen.width &&
    a.screen.height === b.screen.height &&
    a.scale === b.scale &&
    a.fontScale === b.fontScale
  );
}

/**
 * React Native's `Dimensions`, set from each layout applied: natively, `WindowLayoutDeviceInfo` sends none of its own,
 * so they change in the same pass as everything laid out from the layout.
 */
function setDimensions(layout: WindowLayout) {
  const window = { ...layout.window, scale: layout.scale, fontScale: layout.fontScale };
  const screen = { ...layout.screen, scale: layout.scale, fontScale: layout.fontScale };
  const current = Dimensions.get('window');
  const currentScreen = Dimensions.get('screen');
  const isCurrent = (a: typeof window, b: typeof window) =>
    a.width === b.width && a.height === b.height && a.scale === b.scale && a.fontScale === b.fontScale;
  if (isCurrent(window, current) && isCurrent(screen, currentScreen)) return;
  Dimensions.set({ window, screen });
}

// In the background iOS resizes the app for its app switcher snapshots, to the other display's size on a foldable, and
// usually puts it back before it returns. Laying out for those sizes shows as the app reflowing while it comes back.
let backgroundLayout: WindowLayout | null = null;

function applyLayout(layout: WindowLayout) {
  // The startup read can answer after an event with a newer layout.
  if (layout.id <= appliedLayoutId) return;

  if (AppState.currentState === 'background') {
    backgroundLayout = layout;
    return;
  }
  backgroundLayout = null;

  appliedLayoutId = layout.id;
  // Nothing to lay out again, but native may be waiting to see it mounted.
  if (!isSameLayout(currentLayout, layout)) {
    setDimensions(layout);
    currentLayout = layout;
  }
  listeners.forEach((listener) => listener());
}

if (NativeWindowLayout) {
  NativeWindowLayout.onLayoutDidChange((layout) => applyLayout(toWindowLayout(layout)));
  // Read synchronously so code that runs at startup already knows the layout.
  const layout = NativeWindowLayout.getLayout();
  if (layout) applyLayout(toWindowLayout(layout));

  AppState.addEventListener('change', (appState) => {
    if (appState === 'background' || !backgroundLayout) return;
    applyLayout(backgroundLayout);
  });
}
