import Check from 'lucide-react-native/icons/check';
import CircleAlert from 'lucide-react-native/icons/circle-alert';
import { useState } from 'react';
import { useController } from 'react-hook-form';
import { Pressable, TextInput, View, type TextInputProps } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type TextFieldProps = Omit<TextInputProps, 'value' | 'defaultValue' | 'className'> & {
  name: string;
  label: string;
  required?: boolean;
  /** 칸 아래의 도움말 */
  hint?: string;
  /** 화면이 직접 정한 오류. 칸을 벗어나 다시 검사해도 남는다 */
  error?: string;
  /** 칸 오른쪽의 버튼 */
  action?: React.ReactNode;
};

/** AppForm 안의 글 입력 칸. `multiline`이면 여러 줄이다 (001 FR-011, ui-design 8장) */
export function TextField({
  name,
  label,
  required,
  hint,
  error: ownError,
  action,
  multiline,
  onFocus,
  onBlur,
  onChangeText,
  ...input
}: TextFieldProps) {
  const {
    field: { ref, value, onChange, onBlur: onLeave },
    fieldState,
  } = useController({ name });
  const [focused, setFocused] = useState(false);
  const colors = useColors();
  const error = ownError ?? fieldState.error?.message;
  const disabled = input.editable === false;

  // 테두리가 굵어져도 글자가 움직이지 않게 안쪽 여백에서 뺌
  const border = error
    ? 'border-2 border-error px-[15px]'
    : focused
      ? 'border-2 border-primary px-[15px]'
      : disabled
        ? 'border border-surface px-4'
        : 'border border-input-border px-4';
  return (
    <View className="gap-1.5">
      <AppText bold>
        {label}
        {required && (
          <AppText bold tone="primary">
            {' *'}
          </AppText>
        )}
      </AppText>
      {/* 버튼이 생기고 사라져도 입력 칸이 새로 만들어져 초점을 잃지 않게 늘 같은 틀에 둠 */}
      <View className="flex-row gap-2">
        <TextInput
          placeholderTextColor={colors.textMuted}
          {...input}
          ref={ref}
          accessibilityLabel={[label, required && '필수'].filter(Boolean).join(', ')}
          accessibilityHint={[error, hint].filter(Boolean).join(' ') || undefined}
          multiline={multiline}
          textAlignVertical={multiline ? 'top' : 'center'}
          value={value}
          onChangeText={(text) => {
            onChange(text);
            onChangeText?.(text);
          }}
          onFocus={(event) => {
            setFocused(true);
            onFocus?.(event);
          }}
          onBlur={(event) => {
            setFocused(false);
            onLeave();
            onBlur?.(event);
          }}
          className={`min-w-0 flex-1 rounded-control py-2 text-body ${multiline ? 'min-h-24' : 'min-h-12'} ${border} ${disabled ? 'bg-surface text-text-disabled' : 'bg-background text-text'}`}
        />
        {action}
      </View>
      {error && <FieldError>{error}</FieldError>}
      {hint && (
        <AppText variant="caption" tone="muted">
          {hint}
        </AppText>
      )}
    </View>
  );
}

function FieldError({ children }: { children: string }) {
  const colors = useColors();
  return (
    <View accessibilityLiveRegion="polite" className="flex-row items-center gap-1">
      <CircleAlert color={colors.error} size={16} />
      <AppText variant="caption" tone="error" className="flex-1">
        {children}
      </AppText>
    </View>
  );
}

type CheckboxFieldProps = {
  name: string;
  label: string;
  required?: boolean;
  /** 줄 오른쪽 끝의 링크 */
  action?: React.ReactNode;
};

/** 체크 칸 하나. 동의처럼 켜고 끄는 값에 쓴다 */
export function CheckboxField({ name, label, required, action }: CheckboxFieldProps) {
  const { field, fieldState } = useController({ name });
  const colors = useColors();
  const checked = field.value === true;
  return (
    <View>
      <View className="min-h-12 flex-row items-center gap-3">
        <Pressable
          accessibilityRole="checkbox"
          accessibilityLabel={[label, required && '필수'].filter(Boolean).join(', ')}
          accessibilityState={{ checked }}
          onPress={() => field.onChange(!checked)}
          className="min-h-12 flex-1 flex-row items-center gap-2.5"
        >
          <View
            className={`size-5 items-center justify-center rounded border ${checked ? 'border-primary bg-primary' : 'border-input-border bg-background'}`}
          >
            {checked && <Check color={colors.onPrimary} size={14} strokeWidth={3} />}
          </View>
          <AppText className="flex-1">
            {label}
            {required && <AppText tone="muted">{' (필수)'}</AppText>}
          </AppText>
        </Pressable>
        {action}
      </View>
      {fieldState.error?.message && <FieldError>{fieldState.error.message}</FieldError>}
    </View>
  );
}
