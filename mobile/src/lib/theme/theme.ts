import AsyncStorage from '@react-native-async-storage/async-storage';
import { colorScheme } from 'nativewind';

export const THEME_MODES = ['light', 'dark', 'system'] as const;
export type ThemeMode = (typeof THEME_MODES)[number];

export const THEME_KEY = 'gb_theme';

let current: ThemeMode = 'system';
const listeners = new Set<() => void>();

export const getThemeMode = () => current;

export function subscribeThemeMode(listener: () => void) {
  listeners.add(listener);
  return () => void listeners.delete(listener);
}

function apply(mode: ThemeMode) {
  current = mode;
  colorScheme.set(mode);
  listeners.forEach((listener) => listener());
}

/** 이 기기에서 고른 화면 모드를 적용한다. 고른 적이 없거나 읽지 못하면 기기 설정을 따른다 (001 FR-020) */
export async function loadThemeMode() {
  const saved = await AsyncStorage.getItem(THEME_KEY).catch(() => null);
  apply(THEME_MODES.find((mode) => mode === saved) ?? 'system');
}

export function saveThemeMode(mode: ThemeMode) {
  apply(mode);
  // 저장하지 못해도 이번에 쓰는 동안은 고른 모드를 유지
  AsyncStorage.setItem(THEME_KEY, mode).catch(() => undefined);
}
