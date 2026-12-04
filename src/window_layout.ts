import { AppState, DeviceEventEmitter, Dimensions } from 'react-native';
import { initialWindowMetrics } from 'react-native-safe-area-context';

import NativeWindowLayout, { type NativeLayout } from './specs/NativeWindowLayout';

export type HingeStatus = 'none' | 'unknown' | 'closed' | 'partiallyOpen' | 'fullyOpen';
export type VerticalBarEdge = 'left' | 'right';
export type WindowSize = { width: number; height: number };
export type WindowInsets = { top: number; right: number; bottom: number; left: number };

/**
 * The window's size, safe area, bar edge and hinge, read natively at one moment once a change to any of them has
 * finished.
 */
export type WindowLayout = {
  id: number;
  hingeStatus: HingeStatus;
  isFoldable: boolean;
  /** Open far enough to use the inner display. Always false without a hinge. */
  isUnfolded: boolean;
  window: WindowSize;
  /** The edge the system's bars run down, or null while they run along the top and bottom. */
  verticalBarEdge: VerticalBarEdge | null;
  insets: WindowInsets;
  /** The screen the window is on, in the window's orientation. */
  screen: WindowSize;
  scale: number;
  fontScale: number;
};

type ScaledSize = WindowSize & { scale: number; fontScale: number };

const DIMENSIONS_EVENT = 'didUpdateDimensions';

/** The layout until native reports one. Without the native module it's the only one. Id 0 is never waited on. */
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

let currentLayout = launchLayout();
let appliedLayoutId = 0;
let backgroundLayout: WindowLayout | null = null;
let isSendingDimensions = false;
const listeners = new Set<() => void>();
const warnings = new Set<string>();

/** The layout last applied, or the launch layout until native reports one. */
export function getWindowLayout() {
  return currentLayout;
}

/** The id of the layout last applied, including one identical to the current layout. */
export function getAppliedLayoutId() {
  return appliedLayoutId;
}

/** Calls `listener` each time a layout is applied. Returns an unsubscribe. */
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

function isSameSize(a: ScaledSize, b: ScaledSize) {
  return a.width === b.width && a.height === b.height && a.scale === b.scale && a.fontScale === b.fontScale;
}

function warnOnce(key: string, message: string) {
  if (warnings.has(key)) return;
  warnings.add(key);
  console.warn(`[react-native-window-layout] ${message}`);
}

/**
 * Sends React Native's own dimensions event with the layout's window and screen. `Dimensions` and some libraries listen
 * for it.
 */
function sendDimensions(layout: WindowLayout) {
  const window = { ...layout.window, scale: layout.scale, fontScale: layout.fontScale };
  const screen = { ...layout.screen, scale: layout.scale, fontScale: layout.fontScale };
  if (isSameSize(window, Dimensions.get('window')) && isSameSize(screen, Dimensions.get('screen'))) return;

  isSendingDimensions = true;
  try {
    DeviceEventEmitter.emit(DIMENSIONS_EVENT, { window, screen });
  } finally {
    isSendingDimensions = false;
  }
  if (__DEV__ && !isSameSize(window, Dimensions.get('window'))) {
    warnOnce('lost', `Dimensions ignored ${DIMENSIONS_EVENT}. React Native has changed how Dimensions updates.`);
  }
}

/**
 * Drops the dimensions events React Native sends from its own measurements. They arrive on their own schedule.
 * Native events reach JS as calls to the device event emitter's `emit`.
 */
function dropReactNativeDimensions() {
  const emit = DeviceEventEmitter.emit;
  DeviceEventEmitter.emit = function (this: typeof DeviceEventEmitter, eventType: string, ...args: unknown[]) {
    if (eventType === DIMENSIONS_EVENT && !isSendingDimensions) return;
    return emit.call(this, eventType, ...args);
  } as typeof emit;

  if (__DEV__) {
    if (DeviceEventEmitter.listenerCount(DIMENSIONS_EVENT) === 0) {
      warnOnce('unheard', `Dimensions doesn't listen for ${DIMENSIONS_EVENT}. React Native has changed how Dimensions updates.`);
    }
    Dimensions.addEventListener('change', () => {
      if (isSendingDimensions) return;
      warnOnce('leaked', `Dimensions changed outside a window layout. React Native has changed how it sends ${DIMENSIONS_EVENT}.`);
    });
  }
}

function applyLayout(layout: WindowLayout) {
  // The startup read can return after an event with a newer layout.
  if (layout.id <= appliedLayoutId) return;

  // iOS resizes a backgrounded app for its app switcher snapshots and usually puts it back before it returns.
  if (AppState.currentState === 'background') {
    backgroundLayout = layout;
    return;
  }
  backgroundLayout = null;

  appliedLayoutId = layout.id;
  if (!isSameLayout(currentLayout, layout)) {
    sendDimensions(layout);
    currentLayout = layout;
  }
  listeners.forEach((listener) => listener());
}

if (NativeWindowLayout) {
  dropReactNativeDimensions();
  NativeWindowLayout.onLayoutDidChange((layout) => applyLayout(toWindowLayout(layout)));
  const layout = NativeWindowLayout.getLayout();
  if (layout) applyLayout(toWindowLayout(layout));

  AppState.addEventListener('change', (appState) => {
    if (appState === 'background' || !backgroundLayout) return;
    applyLayout(backgroundLayout);
  });
}
