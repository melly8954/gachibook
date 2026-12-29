import { formatDateTime } from '@gachibook/shared';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import type { NotificationItem } from '@/lib/notification/notifications';
import { useColors } from '@/lib/theme/useColors';

type NotificationRowProps = { notification: NotificationItem; onOpen: () => void };

/** 알림함의 한 줄. 누르면 내용 창이 열린다 (ui-design 8장) */
export function NotificationRow({ notification, onOpen }: NotificationRowProps) {
  const colors = useColors();
  const { message, read, createdAt } = notification;
  // 한 줄만 보이므로 줄바꿈 뒤의 글도 이어서 보임
  const detail = notification.detail?.replace(/\s+/g, ' ');
  const receivedAt = formatDateTime(createdAt);
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={[read ? null : '안 읽음', message, detail, receivedAt].filter(Boolean).join(', ')}
      onPress={onOpen}
      className="flex-row gap-2.5 border-b border-divider py-3"
    >
      {/* 읽은 알림도 점의 자리를 비워 글의 왼쪽을 맞춤 */}
      <View className={`mt-2 size-2 rounded-pill ${read ? '' : 'bg-primary-fill'}`} />
      <View className="flex-1 gap-1">
        <AppText bold={!read}>{message}</AppText>
        {detail && (
          <AppText tone="muted" numberOfLines={1}>
            {detail}
          </AppText>
        )}
        <AppText variant="caption" tone="muted">
          {receivedAt}
        </AppText>
      </View>
      <View className="self-center">
        <ChevronRight color={colors.textMuted} size={20} />
      </View>
    </Pressable>
  );
}
