import type { TurboModule } from 'react-native';
import { TurboModuleRegistry } from 'react-native';
import type { EventEmitter } from 'react-native/Libraries/Types/CodegenTypes';

export type NativeLayout = {
  layoutId: number;
  hingeStatus: string;
  isUnfolded: boolean;
  verticalBarEdge: string | null;
  windowSize: { width: number; height: number };
  safeAreaInsets: { top: number; right: number; bottom: number; left: number };
  screenSize: { width: number; height: number };
  scale: number;
  fontScale: number;
};

export interface Spec extends TurboModule {
  readonly onLayoutDidChange: EventEmitter<NativeLayout>;

  /** The layout last reported, or null before the window first lays out. */
  getLayout(): NativeLayout | null;
}

export default TurboModuleRegistry.get<Spec>('WindowLayout');
