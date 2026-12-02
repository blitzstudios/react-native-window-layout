import React from 'react';
import { StyleSheet, View } from 'react-native';

import { useAppliedLayoutId } from './hooks';

/** Native looks for this test id, plus the layout's id (see `WindowLayoutMarkerTestIDPrefix`). */
const MARKER_TEST_ID_PREFIX = 'window-layout-';

/**
 * An empty view for the layout last applied. It's mounted in the same native transaction as everything rendered for
 * that layout, so native can uncover a window that just moved display or turned once the new layout's views are in
 * place, rather than when JS has merely committed them. Mount it once, near the root, where it's always mounted.
 */
export const WindowLayoutMarker = React.memo(function WindowLayoutMarker() {
  const layoutId = useAppliedLayoutId();
  if (!layoutId) return null;

  return (
    <View
      testID={`${MARKER_TEST_ID_PREFIX}${layoutId}`}
      collapsable={false}
      pointerEvents="none"
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
      style={styles.marker}
    />
  );
});

const styles = StyleSheet.create({
  marker: {
    position: 'absolute',
    width: 0,
    height: 0,
  },
});
