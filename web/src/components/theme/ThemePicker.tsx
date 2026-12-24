'use client';

import { useSyncExternalStore } from 'react';

import { readThemeMode, saveThemeMode, THEME_MODES } from '@/lib/theme/theme';

const LABELS = { light: '라이트', dark: '다크', system: '시스템' };

const listeners = new Set<() => void>();
const subscribe = (listener: () => void) => {
  listeners.add(listener);
  return () => listeners.delete(listener);
};

/** 화면 모드 선택 (001 FR-020). 손님 웹에서만 쓴다 */
export function ThemePicker() {
  const selected = useSyncExternalStore(subscribe, readThemeMode, () => null);
  return (
    <fieldset className="flex overflow-hidden rounded-control border border-input-border">
      <legend className="sr-only">화면 모드</legend>
      {THEME_MODES.map((mode) => (
        <label
          key={mode}
          className="flex h-12 flex-1 cursor-pointer items-center justify-center font-bold text-text-muted has-checked:bg-selected has-checked:text-selected-text has-focus-visible:outline-2 has-focus-visible:-outline-offset-2 has-focus-visible:outline-primary"
        >
          <input
            type="radio"
            name="theme"
            className="sr-only"
            checked={selected === mode}
            onChange={() => {
              saveThemeMode(mode);
              listeners.forEach((listener) => listener());
            }}
          />
          {LABELS[mode]}
        </label>
      ))}
    </fieldset>
  );
}
