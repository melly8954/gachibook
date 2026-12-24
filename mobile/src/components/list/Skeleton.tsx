import { View } from 'react-native';

/** 처음 불러오는 동안의 카드 모양 자리 표시 (ui-design 8장) */
export function Skeleton({ count = 4 }: { count?: number }) {
  return (
    <View accessible accessibilityLabel="불러오는 중" accessibilityState={{ busy: true }} className="gap-4">
      {Array.from({ length: count }, (_, index) => (
        <View key={index} className="h-28 rounded-card bg-surface" />
      ))}
    </View>
  );
}
