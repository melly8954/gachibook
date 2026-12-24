import { View } from 'react-native';

import { Screen } from '@/components/layout/Screen';
import { ThemePicker } from '@/components/theme/ThemePicker';
import { AppText } from '@/components/ui/AppText';

// TODO: 내 정보 화면의 나머지 내용 (specs/004-member-account)
export default function MeScreen() {
  return (
    <Screen tab title="내 정보">
      <View className="gap-3">
        <AppText variant="subtitle">화면 모드</AppText>
        <ThemePicker />
      </View>
    </Screen>
  );
}
