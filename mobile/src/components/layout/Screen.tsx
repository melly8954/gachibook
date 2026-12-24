import { useRouter } from 'expo-router';
import ChevronLeft from 'lucide-react-native/icons/chevron-left';
import { useEffect, useState } from 'react';
import { Keyboard, KeyboardAvoidingView, Pressable, ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type ScreenProps = {
  title?: string;
  /** 하단 탭의 화면. 뒤로 가기를 보이지 않는다 */
  tab?: boolean;
  /** 위쪽 바의 오른쪽 */
  action?: React.ReactNode;
  /** 목록과 양식처럼 스스로 스크롤하는 내용이면 false */
  scroll?: boolean;
  children?: React.ReactNode;
};

/** 화면의 뼈대. 위쪽 바와 본문을 두고 상태 표시줄, 시스템 내비게이션, 키보드를 피한다 (ui-design 5·6장) */
export function Screen({ title, tab = false, action, scroll = true, children }: ScreenProps) {
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const colors = useColors();
  const keyboardOpen = useKeyboardOpen();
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
        <View className="min-h-14 flex-row items-center gap-1 border-b border-divider px-4">
          {!tab && (
            <Pressable
              accessibilityRole="button"
              accessibilityLabel="뒤로 가기"
              onPress={goBack}
              className="-ml-3 size-12 items-center justify-center"
            >
              <ChevronLeft color={colors.text} size={24} />
            </Pressable>
          )}
          <AppText accessibilityRole="header" variant="title" className="flex-1">
            {title}
          </AppText>
          {action}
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
