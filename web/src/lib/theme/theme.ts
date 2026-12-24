export const THEME_MODES = ['light', 'dark', 'system'] as const;
export type ThemeMode = (typeof THEME_MODES)[number];

export const THEME_COOKIE = 'gb_theme';
const ONE_YEAR = 60 * 60 * 24 * 365;

/** 고른 적이 없거나 모르는 값이면 기기 설정을 따른다 (001 FR-020) */
export const toThemeMode = (value: string | undefined): ThemeMode =>
  THEME_MODES.find((mode) => mode === value) ?? 'system';

export function readThemeMode(): ThemeMode {
  const cookie = document.cookie.split('; ').find((part) => part.startsWith(`${THEME_COOKIE}=`));
  return toThemeMode(cookie?.split('=')[1]);
}

export function applyTheme(mode: ThemeMode) {
  const systemDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
  document.documentElement.dataset.theme = mode === 'system' ? (systemDark ? 'dark' : 'light') : mode;
}

export function saveThemeMode(mode: ThemeMode) {
  document.cookie = `${THEME_COOKIE}=${mode}; path=/; max-age=${ONE_YEAR}; samesite=lax`;
  applyTheme(mode);
}

/** 화면이 그려지기 전에 기기 설정을 읽어, 밝은 화면이 잠깐 보이는 것을 막는 스크립트 (001 research R11) */
export const SYSTEM_THEME_SCRIPT =
  "if(matchMedia('(prefers-color-scheme: dark)').matches)document.documentElement.dataset.theme='dark'";
