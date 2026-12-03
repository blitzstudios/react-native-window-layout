import React, { useContext, useMemo } from 'react';
import { StyleSheet, View } from 'react-native';
import { SafeAreaFrameContext, SafeAreaInsetsContext, SafeAreaProvider, type SafeAreaProviderProps } from 'react-native-safe-area-context';

import { useWindowLayout } from './hooks';
import NativeWindowLayout from './specs/NativeWindowLayout';

/**
 * The safe area as the window layout has it, so it changes in the same render as the window rather than a pass later
 * when `react-native-safe-area-context` reports it. Mount it just inside a `SafeAreaProvider` that fills the window.
 * Where there's no native module it passes the native provider's values through.
 */
export const WindowLayoutSafeArea = React.memo(function WindowLayoutSafeArea({ children }: React.PropsWithChildren) {
  const layout = useWindowLayout();
  const nativeInsets = useContext(SafeAreaInsetsContext);
  const nativeFrame = useContext(SafeAreaFrameContext);

  const { window } = layout;
  const frame = useMemo(() => ({ x: 0, y: 0, width: window.width, height: window.height }), [window]);

  return (
    <SafeAreaFrameContext.Provider value={NativeWindowLayout ? frame : nativeFrame}>
      <SafeAreaInsetsContext.Provider value={NativeWindowLayout ? layout.insets : nativeInsets}>{children}</SafeAreaInsetsContext.Provider>
    </SafeAreaFrameContext.Provider>
  );
});

/**
 * The safe area contexts for the window, from the window layout alone: no native provider measures the safe area again
 * and reports it a pass later.
 */
const WindowLayoutSafeAreaRoot = React.memo(function WindowLayoutSafeAreaRoot({ children, style }: SafeAreaProviderProps) {
  const layout = useWindowLayout();

  const { window, insets } = layout;
  const frame = useMemo(() => ({ x: 0, y: 0, width: window.width, height: window.height }), [window]);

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
