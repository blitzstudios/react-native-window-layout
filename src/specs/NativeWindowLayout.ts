import type { TurboModule } from 'react-native';
import { TurboModuleRegistry } from 'react-native';
import type { EventEmitter } from 'react-native/Libraries/Types/CodegenTypes';

/** The window's layout as one snapshot, read natively at one moment once a change to any of it has finished. */
export type NativeLayout = {
  layoutId: number;
  hingeStatus: string;
  isUnfolded: boolean;
  /** `left` or `right`, or null while the system lays its bars out along the top and bottom. */
  verticalBarEdge: string | null;
  windowSize: { width: number; height: number };
  safeAreaInsets: { top: number; right: number; bottom: number; left: number };
  /** The screen the window is on, in the window's orientation. */
  screenSize: { width: number; height: number };
  /** Pixels per point. */
  scale: number;
  /** The text size multiplier the system's text size setting asks for. */
  fontScale: number;
};

export interface Spec extends TurboModule {
  /** Each new layout, once a fold, rotation, or change to the safe area or bar edge has finished. */
  readonly onLayoutDidChange: EventEmitter<NativeLayout>;

  /** The layout last reported, or null until the window has first laid out and on devices that don't report one. */
  getLayout(): NativeLayout | null;
}

/** Null on Android, and on binaries built without the package. */
export default TurboModuleRegistry.get<Spec>('WindowLayout');
