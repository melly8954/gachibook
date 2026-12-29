import { KeyboardAvoidingView, Modal, Pressable, ScrollView, View } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';

type ConfirmDialogProps = {
  open: boolean;
  /** 제목 위의 보조 글. 있으면 제목은 소제목 크기다 */
  caption?: string;
  title: string;
  /** 처리의 대상과 결과 */
  body?: string;
  /** 글만으로 부족할 때 `body` 대신 넣는 내용 */
  children?: React.ReactNode;
  /** "확인"이 아니라 처리 이름. 예: 예약 취소. 없으면 닫기만 있는 알림 창이다 */
  confirmLabel?: string;
  /** 되돌리는 처리처럼 위험하지 않으면 primary */
  confirmVariant?: 'danger' | 'primary';
  confirmDisabled?: boolean;
  closeLabel?: string;
  /** 처리 중. 창을 닫거나 다시 누를 수 없다 */
  pending?: boolean;
  /** 내용만 보이는 창. 바깥을 눌러도 닫힌다 (ui-design 8장 내용 창) */
  dismissible?: boolean;
  onConfirm?: () => void;
  onClose: () => void;
};

/**
 * 되돌릴 수 없는 처리 전의 확인 창 (001 FR-010, ui-design 8장)
 *
 * 짧은 안내는 이 창 뒤에 가려지므로, 처리가 끝나면 실패했을 때도 창을 먼저 닫는다.
 */
export function ConfirmDialog({
  open,
  caption,
  title,
  body,
  children,
  confirmLabel,
  confirmVariant = 'danger',
  confirmDisabled,
  closeLabel = '닫기',
  pending = false,
  dismissible = false,
  onConfirm,
  onClose,
}: ConfirmDialogProps) {
  return (
    <Modal
      visible={open}
      transparent
      animationType="fade"
      statusBarTranslucent
      navigationBarTranslucent
      onRequestClose={() => {
        if (!pending) {
          onClose();
        }
      }}
    >
      {/* 입력 칸이 있는 창에서 키보드가 칸과 버튼을 가리지 않게 하고, 그래도 좁으면 창 안에서 스크롤 */}
      <KeyboardAvoidingView behavior="padding" className="flex-1 items-center justify-center bg-black/40 px-4">
        {/* 화면 읽기 도구에는 닫기 버튼이 따로 있어 읽히지 않게 함 */}
        {dismissible && (
          <Pressable
            testID="dialog-outside"
            accessible={false}
            importantForAccessibility="no-hide-descendants"
            onPress={onClose}
            className="absolute inset-0"
          />
        )}
        <ScrollView
          accessibilityViewIsModal
          keyboardShouldPersistTaps="handled"
          className="my-4 w-full max-w-[400px] grow-0 rounded-card border border-transparent bg-card shadow-floating dark:shadow-none dark:border-divider"
          contentContainerClassName="p-6"
        >
          {caption && (
            <AppText variant="caption" tone="muted" className="mb-2">
              {caption}
            </AppText>
          )}
          <AppText accessibilityRole="header" variant={caption ? 'subtitle' : 'title'}>
            {title}
          </AppText>
          {body && (
            <AppText tone="muted" className="mt-2">
              {body}
            </AppText>
          )}
          {children && <View className="mt-2 gap-2">{children}</View>}
          <View className="mt-5 gap-2">
            {confirmLabel && (
              <Button variant={confirmVariant} onPress={onConfirm} loading={pending} disabled={confirmDisabled}>
                {confirmLabel}
              </Button>
            )}
            <Button onPress={onClose} disabled={pending}>
              {closeLabel}
            </Button>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </Modal>
  );
}
