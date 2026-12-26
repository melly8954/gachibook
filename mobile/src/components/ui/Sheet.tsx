import { Modal, Pressable, ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { AppText } from './AppText';
import { Button } from './Button';

type SheetProps = { open: boolean; title: string; onClose: () => void; children: React.ReactNode };

/** 화면 아래에서 올라오는 고르기 창 (ui-design 8장 "필터 고르기") */
export function Sheet({ open, title, onClose, children }: SheetProps) {
  const insets = useSafeAreaInsets();
  return (
    <Modal
      visible={open}
      transparent
      animationType="slide"
      statusBarTranslucent
      navigationBarTranslucent
      onRequestClose={onClose}
    >
      <View className="flex-1 justify-end">
        {/* 바깥을 눌러 닫기. 화면 낭독기는 닫기 버튼을 씀 */}
        <Pressable accessible={false} onPress={onClose} className="absolute inset-0 bg-black/40" />
        <View
          accessibilityViewIsModal
          className="max-h-[70%] rounded-t-card bg-card"
          style={{ paddingBottom: insets.bottom }}
        >
          <View className="flex-row items-center justify-between border-b border-divider py-1 pl-4 pr-1">
            <AppText accessibilityRole="header" variant="subtitle">
              {title}
            </AppText>
            <Button variant="text" onPress={onClose}>
              닫기
            </Button>
          </View>
          <ScrollView className="grow-0" contentContainerClassName="px-4 py-2">
            {children}
          </ScrollView>
        </View>
      </View>
    </Modal>
  );
}
