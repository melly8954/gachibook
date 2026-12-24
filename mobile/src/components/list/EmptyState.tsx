import type { LucideIcon } from 'lucide-react-native';
import Inbox from 'lucide-react-native/icons/inbox';
import { View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type EmptyStateProps = {
  icon?: LucideIcon;
  /** 비어 있는 이유 */
  message: string;
  /** 다음에 할 수 있는 일의 버튼 */
  action?: React.ReactNode;
};

/** 빈 목록 안내 (001 FR-013) */
export function EmptyState({ icon: Icon = Inbox, message, action }: EmptyStateProps) {
  const colors = useColors();
  return (
    <View className="flex-1 items-center justify-center gap-4 py-16">
      <Icon color={colors.textMuted} size={48} />
      <AppText className="text-center">{message}</AppText>
      {action}
    </View>
  );
}
