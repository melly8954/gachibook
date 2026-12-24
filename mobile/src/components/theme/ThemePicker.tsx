import { useSyncExternalStore } from 'react';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { getThemeMode, saveThemeMode, subscribeThemeMode, THEME_MODES } from '@/lib/theme/theme';

const LABELS = { light: '라이트', dark: '다크', system: '시스템' };

/** 화면 모드 선택 (001 FR-020) */
export function ThemePicker() {
  const selected = useSyncExternalStore(subscribeThemeMode, getThemeMode);
  return (
    <View
      accessibilityRole="radiogroup"
      accessibilityLabel="화면 모드"
      className="flex-row overflow-hidden rounded-control border border-input-border"
    >
      {THEME_MODES.map((mode) => (
        <Pressable
          key={mode}
          accessibilityRole="radio"
          accessibilityLabel={LABELS[mode]}
          accessibilityState={{ checked: selected === mode }}
          onPress={() => saveThemeMode(mode)}
          className={`min-h-12 flex-1 items-center justify-center ${selected === mode ? 'bg-selected' : ''}`}
        >
          <AppText bold tone={selected === mode ? 'selected' : 'muted'}>
            {LABELS[mode]}
          </AppText>
        </Pressable>
      ))}
    </View>
  );
}
