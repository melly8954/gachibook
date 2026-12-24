'use client';

import { useLayoutEffect } from 'react';

import { applyTheme, readThemeMode, type ThemeMode } from '@/lib/theme/theme';

/** 서버가 `<html>`을 다시 그려 준 뒤나 기기 설정이 바뀐 뒤에도 고른 모드를 유지 */
export function ThemeSync({ mode }: { mode: ThemeMode }) {
  useLayoutEffect(() => {
    const apply = () => applyTheme(readThemeMode());
    apply();
    const query = window.matchMedia('(prefers-color-scheme: dark)');
    query.addEventListener('change', apply);
    return () => query.removeEventListener('change', apply);
  }, [mode]);
  return null;
}
