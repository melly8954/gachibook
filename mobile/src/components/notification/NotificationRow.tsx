import { formatDateTime } from '@gachibook/shared';
import { Pressable, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import type { NotificationItem } from '@/lib/notification/notifications';

type NotificationRowProps = { notification: NotificationItem; onOpen: () => void };

/** 알림함의 한 줄 (ui-design 8장) */
export function NotificationRow({ notification, onOpen }: NotificationRowProps) {
  const { message, detail, read, createdAt } = notification;
  const receivedAt = formatDateTime(createdAt);
  return (
    <Pressable
      accessibilityRole="link"
      accessibilityLabel={[read ? null : '안 읽음', message, detail, receivedAt].filter(Boolean).join(', ')}
      onPress={onOpen}
      className="flex-row gap-2.5 border-b border-divider py-3"
    >
      {/* 읽은 알림도 점의 자리를 비워 글의 왼쪽을 맞춤 */}
      <View className={`mt-2 size-2 rounded-pill ${read ? '' : 'bg-primary-fill'}`} />
      <View className="flex-1 gap-1">
        <AppText bold={!read}>{message}</AppText>
        {detail && (
          <AppText tone="muted" numberOfLines={2}>
            {detail}
          </AppText>
        )}
        <AppText variant="caption" tone="muted">
          {receivedAt}
        </AppText>
      </View>
    </Pressable>
  );
}
