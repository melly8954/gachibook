import Bell from 'lucide-react-native/icons/bell';
import CircleAlert from 'lucide-react-native/icons/circle-alert';
import CircleCheck from 'lucide-react-native/icons/circle-check';
import X from 'lucide-react-native/icons/x';
import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react';
import { Pressable, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

const SHORT_MS = 3000;
const MAX_VISIBLE = 3;
/** 하단 탭(64px) 위 16px */
const ABOVE_TABS = 80;
const BOX =
  'min-h-12 flex-row items-center gap-3 rounded-control border border-divider bg-card pl-4 shadow-floating dark:shadow-none';

type ToastItem = { id: number; message: string } & ({ kind: 'success' | 'error' } | { kind: 'arrived'; onPress: () => void });
type ShowToast = Record<'success' | 'error', (message: string) => void> & {
  /** 사용 중 도착한 알림. 누르면 `onPress`를 부른다 (009 FR-006) */
  arrived: (message: string, onPress: () => void) => void;
};

const ToastContext = createContext<ShowToast>({
  success: () => undefined,
  error: () => undefined,
  arrived: () => undefined,
});

/** 처리 결과와 도착한 알림의 짧은 안내. 실패만 닫을 때까지 보인다 (001 FR-010, ui-design 7장) */
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }: { children: React.ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const nextId = useRef(0);
  const insets = useSafeAreaInsets();
  const colors = useColors();

  const close = useCallback((id: number) => setToasts((items) => items.filter((item) => item.id !== id)), []);
  const show = useMemo<ShowToast>(() => {
    const add = (toItem: (id: number) => ToastItem) => {
      const id = nextId.current++;
      setToasts((items) => [...items, toItem(id)]);
      return id;
    };
    const addShort = (toItem: (id: number) => ToastItem) => {
      const id = add(toItem);
      setTimeout(() => close(id), SHORT_MS);
    };
    return {
      success: (message) => addShort((id) => ({ id, kind: 'success', message })),
      error: (message) => void add((id) => ({ id, kind: 'error', message })),
      arrived: (message, onPress) => addShort((id) => ({ id, kind: 'arrived', message, onPress })),
    };
  }, [close]);

  return (
    <ToastContext value={show}>
      {children}
      <View pointerEvents="box-none" className="absolute inset-x-4 gap-2" style={{ bottom: insets.bottom + ABOVE_TABS }}>
        {/* 넷 이상이면 최근 것부터 보이고, 닫으면 앞의 것이 나타남 */}
        {toasts.slice(-MAX_VISIBLE).map((toast) =>
          toast.kind === 'arrived' ? (
            <Pressable
              key={toast.id}
              accessibilityRole="link"
              accessibilityLabel={toast.message}
              accessibilityLiveRegion="polite"
              onPress={() => {
                close(toast.id);
                toast.onPress();
              }}
              className={BOX}
            >
              <Bell color={colors.primary} size={20} />
              <AppText numberOfLines={2} className="flex-1 py-3 pr-4">
                {toast.message}
              </AppText>
            </Pressable>
          ) : (
            <View
              key={toast.id}
              accessibilityRole={toast.kind === 'error' ? 'alert' : undefined}
              accessibilityLiveRegion={toast.kind === 'error' ? 'assertive' : 'polite'}
              className={BOX}
            >
              {toast.kind === 'error' ? (
                <CircleAlert color={colors.error} size={20} />
              ) : (
                <CircleCheck color={colors.success} size={20} />
              )}
              <AppText className="flex-1 py-3 pr-4">{toast.message}</AppText>
              {toast.kind === 'error' && (
                <Pressable
                  accessibilityRole="button"
                  accessibilityLabel="닫기"
                  onPress={() => close(toast.id)}
                  className="-ml-3 size-12 items-center justify-center"
                >
                  <X color={colors.textMuted} size={20} />
                </Pressable>
              )}
            </View>
          ),
        )}
      </View>
    </ToastContext>
  );
}
