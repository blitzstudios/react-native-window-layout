import { useSyncExternalStore } from 'react';

import { getAppliedLayoutId, getWindowLayout, subscribeToWindowLayout, type WindowLayout } from './window_layout';

export function useWindowLayout() {
  return useSyncExternalStore(subscribeToWindowLayout, getWindowLayout, getWindowLayout);
}

/**
 * Re-renders only when `selector`'s result changes. It has to return the same value for the same layout, such as a
 * primitive, or an object the layout holds like its `window` or `insets`.
 */
export function useWindowLayoutSelector<T>(selector: (layout: WindowLayout) => T) {
  const getSnapshot = () => selector(getWindowLayout());
  return useSyncExternalStore(subscribeToWindowLayout, getSnapshot, getSnapshot);
}

export function useAppliedLayoutId() {
  return useSyncExternalStore(subscribeToWindowLayout, getAppliedLayoutId, getAppliedLayoutId);
}
