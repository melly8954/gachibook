import CircleAlert from 'lucide-react-native/icons/circle-alert';
import CircleCheck from 'lucide-react-native/icons/circle-check';
import X from 'lucide-react-native/icons/x';
import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react';
import { Pressable, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

const SUCCESS_MS = 3000;
const MAX_VISIBLE = 3;
/** 하단 탭(64px) 위 16px */
const ABOVE_TABS = 80;

type ToastItem = { id: number; kind: 'success' | 'error'; message: string };
type ShowToast = Record<ToastItem['kind'], (message: string) => void>;

const ToastContext = createContext<ShowToast>({ success: () => undefined, error: () => undefined });

/** 처리 결과의 짧은 안내. 성공은 잠깐, 실패는 닫을 때까지 보인다 (001 FR-010, ui-design 7장) */
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }: { children: React.ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const nextId = useRef(0);
  const insets = useSafeAreaInsets();
  const colors = useColors();

  const close = useCallback((id: number) => setToasts((items) => items.filter((item) => item.id !== id)), []);
  const show = useMemo<ShowToast>(() => {
    const add = (kind: ToastItem['kind'], message: string) => {
      const id = nextId.current++;
      setToasts((items) => [...items, { id, kind, message }]);
      return id;
    };
    return {
      success: (message) => {
        const id = add('success', message);
        setTimeout(() => close(id), SUCCESS_MS);
      },
      error: (message) => void add('error', message),
    };
  }, [close]);

  return (
    <ToastContext value={show}>
      {children}
      <View pointerEvents="box-none" className="absolute inset-x-4 gap-2" style={{ bottom: insets.bottom + ABOVE_TABS }}>
        {/* 넷 이상이면 최근 것부터 보이고, 닫으면 앞의 것이 나타남 */}
        {toasts.slice(-MAX_VISIBLE).map(({ id, kind, message }) => (
          <View
            key={id}
            accessibilityRole={kind === 'error' ? 'alert' : undefined}
            accessibilityLiveRegion={kind === 'error' ? 'assertive' : 'polite'}
            className="min-h-12 flex-row items-center gap-3 rounded-control border border-divider bg-card pl-4 shadow-floating dark:shadow-none"
          >
            {kind === 'error' ? (
              <CircleAlert color={colors.error} size={20} />
            ) : (
              <CircleCheck color={colors.success} size={20} />
            )}
            <AppText className="flex-1 py-3 pr-4">{message}</AppText>
            {kind === 'error' && (
              <Pressable
                accessibilityRole="button"
                accessibilityLabel="닫기"
                onPress={() => close(id)}
                className="-ml-3 size-12 items-center justify-center"
              >
                <X color={colors.textMuted} size={20} />
              </Pressable>
            )}
          </View>
        ))}
      </View>
    </ToastContext>
  );
}
