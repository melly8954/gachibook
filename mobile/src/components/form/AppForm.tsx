import { errorKind, POLITE_COPY, type ApiClientError } from '@gachibook/shared';
import { zodResolver } from '@hookform/resolvers/zod';
import { usePreventRemove } from 'expo-router';
import CircleAlert from 'lucide-react-native/icons/circle-alert';
import { useRef, useState } from 'react';
import { FormProvider, get, useForm, type DefaultValues, type FieldValues, type Path } from 'react-hook-form';
import { Keyboard, ScrollView, View, type ScrollViewInstance } from 'react-native';
import type { ZodType } from 'zod';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice, isConflict } from '@/components/feedback/ConflictNotice';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useActionError } from '@/lib/api/useActionError';
import { useColors } from '@/lib/theme/useColors';

type AppFormProps<T extends FieldValues> = {
  schema: ZodType<T, T>;
  /** 모든 칸의 처음 값. 화면에 보이는 순서로 적는다. 빠진 칸은 서버 오류를 그 칸에 보이지 못한다 */
  defaultValues: T;
  /** 화면 아래에 고정하는 주 버튼의 이름 */
  submitLabel: string;
  /** 저장. 실패하면 던진 오류를 양식이 안내한다. 서버가 값을 고쳤으면 고친 값을 돌려준다 */
  onSubmit: (values: T) => Promise<T | void>;
  /** 저장한 뒤의 이동. onSubmit에서 이동하면 이탈 경고가 막는다 */
  onSaved?: () => void;
  /** 동시 수정으로 거절된 뒤 최신 값을 다시 불러온다. `version`이 있는 양식에 필요하다 (001 FR-022) */
  onReload?: () => Promise<T>;
  statusLabel?: (status: string) => string;
  children: React.ReactNode;
};

/**
 * 입력 오류, 서버 오류, 동시 수정, 이탈 경고를 함께 처리하는 양식 (001 FR-011, FR-012, FR-022)
 *
 * `scroll={false}`인 Screen 안에 둔다.
 */
export function AppForm<T extends FieldValues>({
  schema,
  defaultValues,
  submitLabel,
  onSubmit,
  onSaved,
  onReload,
  statusLabel,
  children,
}: AppFormProps<T>) {
  const [formErrors, setFormErrors] = useState<string[]>([]);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);
  const [reloading, setReloading] = useState(false);
  const [leave, setLeave] = useState<(() => void) | null>(null);
  const [leaving, setLeaving] = useState(false);
  const scroll = useRef<ScrollViewInstance>(null);
  const colors = useColors();
  const showActionError = useActionError();
  const form = useForm<T, unknown, T>({
    resolver: zodResolver(schema),
    defaultValues: defaultValues as DefaultValues<T>,
    // 칸을 벗어날 때 처음 검사하고, 그 뒤로는 고치는 대로 다시 검사
    mode: 'onTouched',
  });
  const { isDirty, isSubmitting } = form.formState;

  // 001 FR-012: 뒤로 가기(버튼, 손짓)와 코드의 화면 이동을 막고 나갈지 물음
  const allowLeave = usePreventRemove(isDirty && !leaving, ({ repeat }) => setLeave(() => repeat));

  const scrollToTop = () => scroll.current?.scrollTo({ y: 0 });

  const submit = async (values: T) => {
    // 키보드가 화면 아래쪽의 결과 안내를 가림
    Keyboard.dismiss();
    setFormErrors([]);
    setConflict(null);
    const submitted = JSON.stringify(form.getValues());
    try {
      const saved = await onSubmit(values);
      // 저장하는 동안 더 고친 내용이 있으면 남겨 두고 저장 전으로 봄
      const editedMeanwhile = JSON.stringify(form.getValues()) !== submitted;
      form.reset(saved ?? values, { keepValues: editedMeanwhile });
      if (!editedMeanwhile && onSaved) {
        allowLeave();
        onSaved();
      }
    } catch (error) {
      if (isConflict(error)) {
        setConflict(error);
        scrollToTop();
      } else if (errorKind(error) === 'message' && (error as ApiClientError).fieldErrors?.length) {
        showFieldErrors((error as ApiClientError).fieldErrors ?? []);
      } else {
        showActionError(error);
      }
    }
  };

  const showFieldErrors = (errors: { field: string; message: string }[]) => {
    const names: string[] = [];
    const others: string[] = [];
    for (const { field, message } of errors) {
      // 서버는 schedules[0].startAt, react-hook-form은 schedules.0.startAt으로 적음
      const name = field.replace(/\[(\d+)\]/g, '.$1');
      if (get(form.getValues(), name) === undefined) {
        others.push(message);
      } else {
        names.push(name);
        form.setError(name as Path<T>, { type: 'server', message });
      }
    }
    setFormErrors(others);
    if (names.length === 0) {
      scrollToTop();
      return;
    }
    const order = Object.keys(defaultValues);
    const position = (name: string) => order.indexOf(name.split('.')[0]);
    form.setFocus(names.sort((a, b) => position(a) - position(b))[0] as Path<T>);
  };

  const reload = async () => {
    setReloading(true);
    try {
      form.reset(await onReload?.());
      setConflict(null);
    } catch (error) {
      showActionError(error);
    } finally {
      setReloading(false);
    }
  };

  return (
    <FormProvider {...form}>
      <ScrollView
        ref={scroll}
        className="flex-1"
        contentContainerClassName="gap-5 p-4"
        keyboardShouldPersistTaps="handled"
      >
        {conflict && (
          <ConflictNotice error={conflict} statusLabel={statusLabel} loading={reloading} onReload={() => void reload()} />
        )}
        {formErrors.length > 0 && (
          <View
            accessibilityRole="alert"
            accessibilityLiveRegion="assertive"
            className="flex-row gap-2 rounded-control border border-error px-4 py-3"
          >
            <CircleAlert color={colors.error} size={20} />
            <View className="flex-1">
              {formErrors.map((message) => (
                <AppText key={message} tone="error">
                  {message}
                </AppText>
              ))}
            </View>
          </View>
        )}
        {children}
      </ScrollView>
      <View className="border-t border-divider bg-background px-4 pb-4 pt-3">
        <Button variant="primary" loading={isSubmitting} onPress={() => void form.handleSubmit(submit)()}>
          {submitLabel}
        </Button>
      </View>
      <ConfirmDialog
        open={leave !== null}
        title={POLITE_COPY.leaveTitle}
        body={POLITE_COPY.leaveBody}
        confirmLabel="나가기"
        closeLabel="머무르기"
        onConfirm={() => {
          setLeave(null);
          setLeaving(true);
          leave?.();
        }}
        onClose={() => setLeave(null)}
      />
    </FormProvider>
  );
}
