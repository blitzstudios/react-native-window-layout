import React, { useMemo } from 'react';
import { StyleSheet, View } from 'react-native';
import {
  SafeAreaFrameContext,
  SafeAreaInsetsContext,
  SafeAreaProvider as NativeSafeAreaProvider,
  type SafeAreaProviderProps,
} from 'react-native-safe-area-context';

import { useWindowLayout } from './hooks';
import NativeWindowLayout from './specs/NativeWindowLayout';

const LayoutSafeAreaProvider = React.memo(function LayoutSafeAreaProvider({ children, style }: SafeAreaProviderProps) {
  const { window, insets } = useWindowLayout();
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
 * Provides `react-native-safe-area-context`'s insets and frame from the window layout, in the same render as the
 * window. Without the native module it's `react-native-safe-area-context`'s own provider.
 */
export function SafeAreaProvider(props: SafeAreaProviderProps) {
  return NativeWindowLayout ? <LayoutSafeAreaProvider {...props} /> : <NativeSafeAreaProvider {...props} />;
}

const styles = StyleSheet.create({
  fill: {
    flex: 1,
  },
});
