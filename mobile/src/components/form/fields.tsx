import CircleAlert from 'lucide-react-native/icons/circle-alert';
import { useState } from 'react';
import { useController } from 'react-hook-form';
import { TextInput, View, type TextInputProps } from 'react-native';

import { AppText } from '@/components/ui/AppText';
import { useColors } from '@/lib/theme/useColors';

type TextFieldProps = Omit<TextInputProps, 'value' | 'defaultValue' | 'onChangeText' | 'className'> & {
  name: string;
  label: string;
  required?: boolean;
  /** 칸 아래의 도움말 */
  hint?: string;
};

/** AppForm 안의 글 입력 칸. `multiline`이면 여러 줄이다 (001 FR-011, ui-design 8장) */
export function TextField({ name, label, required, hint, multiline, onFocus, onBlur, ...input }: TextFieldProps) {
  const {
    field: { ref, value, onChange, onBlur: onLeave },
    fieldState,
  } = useController({ name });
  const [focused, setFocused] = useState(false);
  const colors = useColors();
  const error = fieldState.error?.message;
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
      <TextInput
        placeholderTextColor={colors.textMuted}
        {...input}
        ref={ref}
        accessibilityLabel={[label, required && '필수'].filter(Boolean).join(', ')}
        accessibilityHint={[error, hint].filter(Boolean).join(' ') || undefined}
        multiline={multiline}
        textAlignVertical={multiline ? 'top' : 'center'}
        value={value}
        onChangeText={onChange}
        onFocus={(event) => {
          setFocused(true);
          onFocus?.(event);
        }}
        onBlur={(event) => {
          setFocused(false);
          onLeave();
          onBlur?.(event);
        }}
        className={`rounded-control py-2 text-body ${multiline ? 'min-h-24' : 'min-h-12'} ${border} ${disabled ? 'bg-surface text-text-disabled' : 'bg-background text-text'}`}
      />
      {error && (
        <View accessibilityLiveRegion="polite" className="flex-row items-center gap-1">
          <CircleAlert color={colors.error} size={16} />
          <AppText variant="caption" tone="error" className="flex-1">
            {error}
          </AppText>
        </View>
      )}
      {hint && (
        <AppText variant="caption" tone="muted">
          {hint}
        </AppText>
      )}
    </View>
  );
}
