import { Tabs } from 'expo-router/js-tabs';
import CalendarDays from 'lucide-react-native/icons/calendar-days';
import House from 'lucide-react-native/icons/house';
import Search from 'lucide-react-native/icons/search';
import UserRound from 'lucide-react-native/icons/user-round';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { useLoginRedirect } from '@/lib/api/ApiProvider';
import { readTokens } from '@/lib/member/tokenStore';
import { useColors } from '@/lib/theme/useColors';

/** 하단 탭 4개. 이름과 경로는 손님 웹과 같다 (ui-design 6장, 001 research R14) */
const TABS = [
  { name: 'index', title: '홈', icon: House },
  // TODO: 경로 확정 (specs/007-program-search)
  { name: 'programs', title: '검색', icon: Search },
  // TODO: 경로 확정 (specs/008-booking)
  { name: 'bookings', title: '내 예약', icon: CalendarDays, memberPath: '/bookings' },
  { name: 'me', title: '내 정보', icon: UserRound, memberPath: '/me' },
];

const TAB_BAR_HEIGHT = 64;

export default function TabsLayout() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { openLogin } = useLoginRedirect();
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
      {TABS.map(({ name, title, icon: Icon, memberPath }) => (
        <Tabs.Screen
          key={name}
          name={name}
          options={{ title, tabBarIcon: ({ color }) => <Icon color={color as string} size={24} /> }}
          listeners={({ navigation }) => ({
            tabPress: (event) => {
              if (!memberPath) {
                return;
              }
              // 001 FR-023: 로그인 전이면 보던 탭 위에 로그인 화면을 열어, 뒤로 가면 보던 탭이 나오게 함
              event.preventDefault();
              void readTokens().then((tokens) => (tokens === null ? openLogin(memberPath) : navigation.navigate(name)));
            },
          })}
        />
      ))}
    </Tabs>
  );
}
