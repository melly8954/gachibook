import { Stack } from 'expo-router';

import { NotFound } from '@/components/error/NotFound';
import { Screen } from '@/components/layout/Screen';

/** 공통 부품을 휴대폰에서 확인하는 화면. 개발 서버로 열었을 때만 보인다 (001 quickstart) */
export default function DevLayout() {
  if (!__DEV__) {
    return (
      <Screen>
        <NotFound />
      </Screen>
    );
  }
  return <Stack screenOptions={{ headerShown: false }} />;
}
