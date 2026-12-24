import { Tabs } from 'expo-router/js-tabs';
import CalendarDays from 'lucide-react-native/icons/calendar-days';
import House from 'lucide-react-native/icons/house';
import Search from 'lucide-react-native/icons/search';
import UserRound from 'lucide-react-native/icons/user-round';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { useColors } from '@/lib/theme/useColors';

/** 하단 탭 4개. 이름과 경로는 손님 웹과 같다 (ui-design 6장, 001 research R14) */
const TABS = [
  { name: 'index', title: '홈', icon: House },
  // TODO: 경로 확정 (specs/007-program-search)
  { name: 'programs', title: '검색', icon: Search },
  // TODO: 경로 확정 (specs/008-booking)
  { name: 'bookings', title: '내 예약', icon: CalendarDays },
  // TODO: 경로 확정 (specs/004-member-account)
  { name: 'me', title: '내 정보', icon: UserRound },
];

const TAB_BAR_HEIGHT = 64;

export default function TabsLayout() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarHideOnKeyboard: true,
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.textMuted,
        tabBarStyle: {
          height: TAB_BAR_HEIGHT + insets.bottom,
          backgroundColor: colors.card,
          borderTopColor: colors.divider,
          elevation: 0,
        },
        tabBarItemStyle: { paddingVertical: 6 },
        tabBarLabelStyle: { fontFamily: 'Pretendard-Bold', fontSize: 12, lineHeight: 16 },
      }}
    >
      {TABS.map(({ name, title, icon: Icon }) => (
        <Tabs.Screen
          key={name}
          name={name}
          options={{ title, tabBarIcon: ({ color }) => <Icon color={color as string} size={24} /> }}
        />
      ))}
    </Tabs>
  );
}
