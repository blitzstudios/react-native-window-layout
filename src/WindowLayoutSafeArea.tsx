import React, { useContext, useMemo } from 'react';
import { SafeAreaFrameContext, SafeAreaInsetsContext, SafeAreaProvider, type SafeAreaProviderProps } from 'react-native-safe-area-context';

import { useWindowLayout } from './hooks';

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

/** A `SafeAreaProvider` with `WindowLayoutSafeArea` inside it. */
export function WindowLayoutSafeAreaProvider({ children, ...props }: SafeAreaProviderProps) {
  return (
    <SafeAreaProvider {...props}>
      <WindowLayoutSafeArea>{children}</WindowLayoutSafeArea>
    </SafeAreaProvider>
  );
}
