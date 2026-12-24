import { Text, View } from 'react-native';

const TONES = {
  yellow: { box: 'bg-badge-yellow', text: 'text-badge-yellow-text' },
  green: { box: 'bg-badge-green', text: 'text-badge-green-text' },
  blue: { box: 'bg-badge-blue', text: 'text-badge-blue-text' },
  gray: { box: 'bg-badge-gray', text: 'text-badge-gray-text' },
};

type StatusBadgeProps = {
  tone: keyof typeof TONES;
  /** packages/shared의 STATUS_LABELS에 있는 이름. 화면마다 따로 적지 않는다 (001 FR-014) */
  label: string;
};

/** 상태 이름표. 상태마다의 색은 ui-design 2장을 따른다 */
export function StatusBadge({ tone, label }: StatusBadgeProps) {
  return (
    <View className={`min-h-6 justify-center self-start rounded-pill px-2 ${TONES[tone].box}`}>
      <Text className={`text-label ${TONES[tone].text}`}>{label}</Text>
    </View>
  );
}
