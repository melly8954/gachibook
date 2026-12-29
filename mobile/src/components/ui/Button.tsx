import { useState } from 'react';
import { ActivityIndicator, Pressable, View } from 'react-native';

import { useColors } from '@/lib/theme/useColors';

import { AppText, type TextTone } from './AppText';

type Variant = 'primary' | 'secondary' | 'text' | 'danger' | 'dangerOutline';

const VARIANTS: Record<Variant, { box: string; pressedBox: string; tone: TextTone; pressedTone: TextTone }> = {
  primary: { box: 'bg-primary', pressedBox: 'bg-primary-pressed', tone: 'onPrimary', pressedTone: 'onPrimary' },
  secondary: {
    box: 'border border-input-border bg-background',
    pressedBox: 'border border-input-border bg-surface',
    tone: 'default',
    pressedTone: 'default',
  },
  text: { box: '', pressedBox: 'bg-surface', tone: 'primary', pressedTone: 'primary' },
  danger: { box: 'bg-error', pressedBox: 'bg-surface', tone: 'onPrimary', pressedTone: 'default' },
  // 확인 창을 여는 되돌리기 어려운 처리의 버튼. 확인 창 안에서는 danger를 씀
  dangerOutline: {
    box: 'border border-error bg-background',
    pressedBox: 'border border-error bg-surface',
    tone: 'error',
    pressedTone: 'error',
  },
};

type ButtonProps = {
  children: string;
  onPress?: () => void;
  variant?: Variant;
  /** 종류가 정한 글자색 대신 쓸 색. 로그아웃처럼 눈에 덜 띄어야 하는 글자 버튼에 쓴다 */
  tone?: TextTone;
  disabled?: boolean;
  /** 처리 중. 폭을 그대로 두고 회전 표시를 보이며 누를 수 없다 */
  loading?: boolean;
  className?: string;
};

/** 버튼 (ui-design 8장) */
export function Button({
  children,
  onPress,
  variant = 'secondary',
  tone: ownTone,
  disabled = false,
  loading = false,
  className = '',
}: ButtonProps) {
  const [pressed, setPressed] = useState(false);
  const colors = useColors();
  const blocked = disabled || loading;
  const { box, pressedBox, tone, pressedTone } = VARIANTS[variant];
  const look = blocked ? (variant === 'text' ? '' : 'bg-surface dark:bg-divider') : pressed ? pressedBox : box;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={children}
      accessibilityState={{ disabled: blocked, busy: loading }}
      disabled={blocked}
      onPress={onPress}
      onPressIn={() => setPressed(true)}
      onPressOut={() => setPressed(false)}
      // 기기 글자 크기를 키워도 잘리지 않게 높이는 최솟값만 정함
      className={`min-h-12 items-center justify-center rounded-control px-5 py-2 ${look} ${className}`}
    >
      <AppText
        bold
        tone={blocked ? 'disabled' : (ownTone ?? (pressed ? pressedTone : tone))}
        className={`text-center ${loading ? 'opacity-0' : ''}`}
      >
        {children}
      </AppText>
      {loading && (
        <View className="absolute inset-0 items-center justify-center">
          <ActivityIndicator color={colors.textMuted} />
        </View>
      )}
    </Pressable>
  );
}
