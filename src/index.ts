import { Marker } from './Marker';
import { SafeAreaProvider } from './SafeAreaProvider';
import type { WindowLayout as Layout } from './window_layout';

export {
  getWindowLayout,
  subscribeToWindowLayout,
  type HingeStatus,
  type VerticalBarEdge,
  type WindowInsets,
  type WindowSize,
} from './window_layout';
export { useWindowLayout, useWindowLayoutSelector } from './hooks';

export type WindowLayout = Layout;

export const WindowLayout = {
  SafeAreaProvider,
  Marker,
};
