import { formatDateTime } from '@gachibook/shared';
import { Text, View } from 'react-native';

// T008 실기기 확인용. 하단 탭 뼈대를 만들 때 바꾼다
export default function Index() {
  return (
    <View className="flex-1 items-center justify-center bg-background">
      <Text className="text-title text-primary">가치북</Text>
      <Text className="text-body text-text">{formatDateTime('2026-12-20T14:00:00+09:00')}</Text>
    </View>
  );
}
