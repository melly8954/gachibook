import { formatUnreadCount } from '@gachibook/shared';
import { useRouter } from 'expo-router';
import Bell from 'lucide-react-native/icons/bell';
import { Pressable, Text, View } from 'react-native';

import { useUnreadCount } from '@/lib/notification/notifications';
import { useColors } from '@/lib/theme/useColors';

/** 알림함으로 가는 아이콘과 안 읽은 수 (ui-design 6·8장). 로그인하지 않았으면 숫자 없이 보인다 */
export function NotificationBell() {
  const router = useRouter();
  const colors = useColors();
  const unread = formatUnreadCount(useUnreadCount().count);
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={unread ? `알림함, 안 읽은 알림 ${unread}개` : '알림함'}
      onPress={() => router.push('/notifications')}
      className="size-12 items-center justify-center"
    >
      <Bell color={colors.text} size={24} />
      {unread && (
        <View className="absolute left-6 top-1.5 h-[18px] min-w-[18px] items-center justify-center rounded-pill bg-primary px-1">
          {/* 작은 배지를 넘치지 않게 기기 글자 크기를 따르지 않음. 숫자는 위의 이름으로 읽힘 */}
          <Text allowFontScaling={false} className="font-bold text-[11px] leading-[14px] text-on-primary">
            {unread}
          </Text>
        </View>
      )}
    </Pressable>
  );
}
