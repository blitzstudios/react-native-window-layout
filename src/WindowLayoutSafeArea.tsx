import React, { useContext, useMemo } from 'react';
import { StyleSheet, View } from 'react-native';
import {
  initialWindowMetrics,
  SafeAreaFrameContext,
  SafeAreaInsetsContext,
  SafeAreaProvider,
  type SafeAreaProviderProps,
} from 'react-native-safe-area-context';

import { useWindowLayout } from './hooks';
import NativeWindowLayout from './specs/NativeWindowLayout';

const ZERO_INSETS = { top: 0, right: 0, bottom: 0, left: 0 };

/**
 * The safe area as the window layout has it, so it changes in the same render as the window rather than a pass later
 * when `react-native-safe-area-context` reports it. Mount it just inside a `SafeAreaProvider` that fills the window.
 * Where there's no layout it passes the native provider's values through.
 */
export const WindowLayoutSafeArea = React.memo(function WindowLayoutSafeArea({ children }: React.PropsWithChildren) {
  const layout = useWindowLayout();
  const nativeInsets = useContext(SafeAreaInsetsContext);
  const nativeFrame = useContext(SafeAreaFrameContext);

  const window = layout?.window;
  const frame = useMemo(() => (window ? { x: 0, y: 0, width: window.width, height: window.height } : null), [window]);

  return (
    <SafeAreaFrameContext.Provider value={frame ?? nativeFrame}>
      <SafeAreaInsetsContext.Provider value={layout?.insets ?? nativeInsets}>{children}</SafeAreaInsetsContext.Provider>
    </SafeAreaFrameContext.Provider>
  );
});

/**
 * The safe area contexts for the window, from the window layout alone where there is one: no native provider measures
 * the safe area again and reports it a pass later. Until the first layout arrives it holds the metrics the app launched
 * with, so nothing remounts when it does.
 */
const WindowLayoutSafeAreaRoot = React.memo(function WindowLayoutSafeAreaRoot({ children, style }: SafeAreaProviderProps) {
  const layout = useWindowLayout();

  const window = layout?.window;
  const frame = useMemo(
    () => (window ? { x: 0, y: 0, width: window.width, height: window.height } : (initialWindowMetrics?.frame ?? { x: 0, y: 0, width: 0, height: 0 })),
    [window],
  );
  const insets = layout?.insets ?? initialWindowMetrics?.insets ?? ZERO_INSETS;

  return (
    <View style={[styles.fill, style]}>
      <SafeAreaFrameContext.Provider value={frame}>
        <SafeAreaInsetsContext.Provider value={insets}>{children}</SafeAreaInsetsContext.Provider>
      </SafeAreaFrameContext.Provider>
    </View>
  );
});

/**
 * A `SafeAreaProvider` for the whole window: fed by the window layout where the native module is present, and by
 * `react-native-safe-area-context`'s own provider elsewhere.
 */
export function WindowLayoutSafeAreaProvider({ children, ...props }: SafeAreaProviderProps) {
  if (NativeWindowLayout) {
    return <WindowLayoutSafeAreaRoot {...props}>{children}</WindowLayoutSafeAreaRoot>;
  }
  return (
    <SafeAreaProvider {...props}>
      <WindowLayoutSafeArea>{children}</WindowLayoutSafeArea>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  fill: {
    flex: 1,
  },
});
