import { formatEdit, type InputFormat } from '@gachibook/shared';
import Check from 'lucide-react-native/icons/check';
import CircleAlert from 'lucide-react-native/icons/circle-alert';
import Eye from 'lucide-react-native/icons/eye';
import EyeOff from 'lucide-react-native/icons/eye-off';
import { useEffect, useState } from 'react';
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
  /** 입력하는 동안 맞출 모양 (ui-design 8장 "입력 중 서식") */
  format?: InputFormat;
};

/**
 * 고친 직후의 커서 자리. RN은 글자가 바뀔 때 커서를 알려 주지 않아, 앞뒤가 그대로인 부분을 빼고 바뀐 곳의 끝을 찾는다
 */
function caretAfterEdit(before: string, after: string): number {
  let same = 0;
  while (same < Math.min(before.length, after.length) && before.at(-1 - same) === after.at(-1 - same)) {
    same += 1;
  }
  return after.length - same;
}

/**
 * AppForm 안의 글 입력 칸. `multiline`이면 여러 줄이고, `secureTextEntry`이면 보기 버튼이 함께 나온다
 * (001 FR-011, ui-design 8장)
 */
export function TextField({
  name,
  label,
  required,
  hint,
  error: ownError,
  action,
  format,
  multiline,
  secureTextEntry,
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
  const [revealed, setRevealed] = useState(false);
  const [caret, setCaret] = useState<number>();
  const colors = useColors();
  // 커서를 옮긴 뒤에는 자리를 풀어 사용자가 다른 곳을 고를 수 있게 함
  useEffect(() => {
    if (caret === undefined) {
      return undefined;
    }
    const timer = setTimeout(() => setCaret(undefined), 50);
    return () => clearTimeout(timer);
  }, [caret]);
  const error = ownError ?? fieldState.error?.message;
  const disabled = input.editable === false;
  const RevealIcon = revealed ? EyeOff : Eye;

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
        <View className="min-w-0 flex-1 justify-center">
          <TextInput
            placeholderTextColor={colors.textMuted}
            keyboardType={format && (format === 'phone' ? 'phone-pad' : 'number-pad')}
            {...input}
            secureTextEntry={secureTextEntry && !revealed}
            selection={caret === undefined ? undefined : { start: caret, end: caret }}
            ref={ref}
            accessibilityLabel={[label, required && '필수'].filter(Boolean).join(', ')}
            accessibilityHint={[error, hint].filter(Boolean).join(' ') || undefined}
            multiline={multiline}
            textAlignVertical={multiline ? 'top' : 'center'}
            value={value}
            onChangeText={(raw) => {
              const edited = format && formatEdit(format, raw, caretAfterEdit(value ?? '', raw));
              const text = edited ? edited.text : raw;
              // 끝에서 이어 쓸 때는 커서가 저절로 끝에 있으므로 중간을 고쳤을 때만 옮김
              setCaret(edited && edited.caret < text.length ? edited.caret : undefined);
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
            className={`rounded-control py-2 text-body ${secureTextEntry ? 'pr-12' : ''} ${multiline ? 'min-h-24' : 'min-h-12'} ${border} ${disabled ? 'bg-surface text-text-disabled' : 'bg-background text-text'}`}
          />
          {secureTextEntry && (
            <Pressable
              accessibilityRole="button"
              accessibilityLabel={revealed ? '입력한 내용 가리기' : '입력한 내용 보기'}
              accessibilityHint={label}
              onPress={() => setRevealed(!revealed)}
              className="absolute inset-y-0 right-0 w-12 items-center justify-center"
            >
              <RevealIcon color={colors.textMuted} size={20} />
            </Pressable>
          )}
        </View>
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
