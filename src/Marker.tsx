import React from 'react';
import { StyleSheet, View } from 'react-native';

import { useAppliedLayoutId } from './hooks';

/** Matches `WindowLayoutMarkerTestIDPrefix` natively. */
const TEST_ID_PREFIX = 'window-layout-';

/**
 * An empty view for the layout last applied. Native keeps a window that moved display or turned covered until this
 * view is mounted, along with everything else rendered for the same layout. Mount it once, near the root.
 */
export const Marker = React.memo(function Marker() {
  const layoutId = useAppliedLayoutId();
  if (!layoutId) return null;

  return (
    <View
      testID={`${TEST_ID_PREFIX}${layoutId}`}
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
