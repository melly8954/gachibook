import '../global.css';

import { DarkTheme, DefaultTheme, Stack, ThemeProvider, type ErrorBoundaryProps } from 'expo-router';
import { useFonts } from 'expo-font';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import * as SystemUI from 'expo-system-ui';
import { useColorScheme } from 'nativewind';
import { useEffect, useMemo, useState } from 'react';

import { TemporaryError } from '@/components/error/TemporaryError';
import { ToastProvider } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { Notifications } from '@/components/notification/NotificationStream';
import { ApiProvider } from '@/lib/api/ApiProvider';
import { loadThemeMode } from '@/lib/theme/theme';
import { useColors } from '@/lib/theme/useColors';

void SplashScreen.preventAutoHideAsync();

// 알림이나 링크로 하위 화면이 먼저 열려도 뒤로 가면 홈이 나오게 함
export const unstable_settings = { anchor: '(tabs)' };

export default function RootLayout() {
  const [fontsLoaded, fontError] = useFonts({
    'Pretendard-Regular': require('pretendard/dist/public/static/Pretendard-Regular.otf'),
    'Pretendard-Bold': require('pretendard/dist/public/static/Pretendard-Bold.otf'),
  });
  const [themeLoaded, setThemeLoaded] = useState(false);
  useEffect(() => {
    void loadThemeMode().finally(() => setThemeLoaded(true));
  }, []);

  // 글꼴을 읽지 못하면 기기 글꼴로 보인다. 고른 모드로 처음부터 그려 화면이 깜빡이지 않게 한다 (001 research R11)
  const ready = (fontsLoaded || fontError !== null) && themeLoaded;
  useEffect(() => {
    if (ready) {
      void SplashScreen.hideAsync();
    }
  }, [ready]);

  const colors = useColors();
  const isDark = useColorScheme().colorScheme === 'dark';
  useEffect(() => {
    void SystemUI.setBackgroundColorAsync(colors.background);
  }, [colors]);
  const navigationTheme = useMemo(() => {
    const base = isDark ? DarkTheme : DefaultTheme;
    return { ...base, colors: { ...base.colors, background: colors.background, card: colors.card } };
  }, [colors, isDark]);

  if (!ready) {
    return null;
  }
  return (
    <ThemeProvider value={navigationTheme}>
      <StatusBar style={isDark ? 'light' : 'dark'} />
      <ToastProvider>
        <ApiProvider>
          <Stack screenOptions={{ headerShown: false }} />
          <Notifications />
        </ApiProvider>
      </ToastProvider>
    </ThemeProvider>
  );
}

/** 화면을 그리다 난 오류도 E-03으로 보인다 (001 FR-015) */
export function ErrorBoundary({ error, retry }: ErrorBoundaryProps) {
  useEffect(() => console.error(error), [error]);
  return (
    <Screen>
      <TemporaryError onRetry={() => void retry()} />
    </Screen>
  );
}
