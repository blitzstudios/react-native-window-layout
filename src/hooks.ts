import { useSyncExternalStore } from 'react';

import { getAppliedLayoutId, getWindowLayout, subscribeToWindowLayout, type WindowLayout } from './window_layout';

/** See `getWindowLayout`. Re-renders only when the layout changes, not when one that changes nothing is applied. */
export function useWindowLayout() {
  return useSyncExternalStore(subscribeToWindowLayout, getWindowLayout, getWindowLayout);
}

/**
 * Part of the layout, re-rendering only when that part changes. `selector` has to return the same value for the same
 * layout: a primitive, or an object the layout holds, such as its `window` or `insets`.
 */
export function useWindowLayoutSelector<T>(selector: (layout: WindowLayout | null) => T) {
  const getSnapshot = () => selector(getWindowLayout());
  return useSyncExternalStore(subscribeToWindowLayout, getSnapshot, getSnapshot);
}

export function useAppliedLayoutId() {
  return useSyncExternalStore(subscribeToWindowLayout, getAppliedLayoutId, getAppliedLayoutId);
}
