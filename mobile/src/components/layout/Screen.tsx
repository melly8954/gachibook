import { useRouter } from 'expo-router';
import ChevronLeft from 'lucide-react-native/icons/chevron-left';
import Settings from 'lucide-react-native/icons/settings';
import { useEffect, useState } from 'react';
import { Keyboard, KeyboardAvoidingView, Pressable, ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { NotificationBell } from '@/components/notification/NotificationBell';
import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type ScreenProps = {
  title?: string;
  /** 하단 탭의 화면. 뒤로 가기 대신 오른쪽에 알림함과 설정으로 가는 아이콘을 보인다 */
  tab?: boolean;
  /** 위쪽 바 없이 뒤로 가기만 둔다. 제목은 화면 낭독기에만 읽힌다 */
  bare?: boolean;
  /** 목록과 양식처럼 스스로 스크롤하는 내용이면 false */
  scroll?: boolean;
  /** 하위 화면의 위쪽 바 오른쪽에 두는 아이콘 버튼 */
  action?: React.ReactNode;
  children?: React.ReactNode;
};

/** 화면의 뼈대. 위쪽 바와 본문을 두고 상태 표시줄, 시스템 내비게이션, 키보드를 피한다 (ui-design 5·6장) */
export function Screen({ title, tab = false, bare = false, scroll = true, action, children }: ScreenProps) {
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const colors = useColors();
  const keyboardOpen = useKeyboardOpen();
  const side = tab ? 'h-12 w-24' : 'size-12';
  const goBack = () => (router.canGoBack() ? router.back() : router.replace('/'));
  return (
    <KeyboardAvoidingView behavior="padding" className="flex-1 bg-background">
      {/*
        탭 화면의 아래쪽 여백은 하단 탭이 갖는다.
        키보드가 열리면 바깥 틀이 시스템 내비게이션까지 피하고, Expo Go에서는 insets.bottom에 키보드 높이도 들어 있어 더하면 두 배가 된다.
      */}
      <View
        className="flex-1"
        style={{ paddingTop: insets.top, paddingBottom: tab || keyboardOpen ? 0 : insets.bottom }}
      >
        <View className={`min-h-14 flex-row items-center px-1 ${bare ? '' : 'border-b border-divider'}`}>
          {/* 한쪽에만 아이콘이 있어도 제목이 화면 가운데에 오게 양쪽 폭을 같게 둠 */}
          <View className={side}>
            {!tab && (
              <Pressable
                accessibilityRole="button"
                accessibilityLabel="뒤로 가기"
                onPress={goBack}
                className="size-12 items-center justify-center"
              >
                <ChevronLeft color={colors.text} size={24} />
              </Pressable>
            )}
          </View>
          {bare ? (
            <View accessible accessibilityRole="header" accessibilityLabel={title} className="flex-1 self-stretch" />
          ) : (
            <AppText accessibilityRole="header" variant="title" numberOfLines={1} className="flex-1 text-center">
              {title}
            </AppText>
          )}
          <View className={`${side} flex-row`}>
            {tab ? (
              <>
                <NotificationBell />
                <Pressable
                  accessibilityRole="button"
                  accessibilityLabel="설정"
                  onPress={() => router.push('/settings')}
                  className="size-12 items-center justify-center"
                >
                  <Settings color={colors.text} size={24} />
                </Pressable>
              </>
            ) : (
              action
            )}
          </View>
        </View>
        {scroll ? (
          <ScrollView className="flex-1" contentContainerClassName="grow p-4" keyboardShouldPersistTaps="handled">
            {children}
          </ScrollView>
        ) : (
          <View className="flex-1">{children}</View>
        )}
      </View>
    </KeyboardAvoidingView>
  );
}

function useKeyboardOpen() {
  const [open, setOpen] = useState(() => Keyboard.isVisible());
  useEffect(() => {
    const shown = Keyboard.addListener('keyboardDidShow', () => setOpen(true));
    const hidden = Keyboard.addListener('keyboardDidHide', () => setOpen(false));
    return () => {
      shown.remove();
      hidden.remove();
    };
  }, []);
  return open;
}
