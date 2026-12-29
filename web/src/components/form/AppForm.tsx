'use client';

import { errorKind, type ApiClientError } from '@gachibook/shared';
import { zodResolver } from '@hookform/resolvers/zod';
import { CircleAlert } from 'lucide-react';
import { createContext, useCallback, useContext, useId, useState } from 'react';
import {
  FormProvider,
  get,
  useForm,
  type DefaultValues,
  type FieldValues,
  type Path,
  type UseFormReturn,
} from 'react-hook-form';
import type { ZodType } from 'zod';

import { ConflictNotice, isConflict } from '@/components/feedback/ConflictNotice';
import { useActionError } from '@/lib/api/useActionError';

import { LeaveWarning } from './LeaveScope';

/** 저장하지 못했지만 화면이 직접 안내했다는 표시. `onSubmit`이 돌려주면 양식은 저장 전 상태로 남는다 */
export const NOT_SAVED = Symbol('NOT_SAVED');

/**
 * 저장한 값을 양식에 반영한다. 저장하는 동안 더 고친 내용이 있으면 남겨 두고 저장 전으로 본다
 *
 * @param submitted 저장하기 직전의 `snapshot(form)`
 */
export function applySaved<T extends FieldValues>(form: UseFormReturn<T, unknown, T>, saved: T, submitted: string) {
  const editedMeanwhile = snapshot(form) !== submitted;
  form.reset(saved, { keepValues: editedMeanwhile });
  if (editedMeanwhile && 'version' in saved) {
    // 다음 저장이 방금 한 자기 저장과 부딪쳐 거절되지 않게 함
    form.setValue('version' as Path<T>, saved.version as never);
  }
}

export const snapshot = <T extends FieldValues>(form: UseFormReturn<T, unknown, T>) => JSON.stringify(form.getValues());

const FormIdContext = createContext<string | undefined>(undefined);

/** AppForm의 id. 양식 밖에 그려지는 버튼을 `form` 속성으로 잇는 데 쓴다 */
export const useFormId = () => useContext(FormIdContext);

type AppFormProps<T extends FieldValues> = {
  schema: ZodType<T, T>;
  /** 모든 칸의 처음 값. 빠진 칸은 서버 오류를 그 칸에 보이지 못한다 */
  defaultValues: T;
  /** 저장. 실패하면 던진 오류를 양식이 안내한다. 서버가 값을 고쳤으면 고친 값을 돌려준다 */
  onSubmit: (values: T, form: UseFormReturn<T, unknown, T>) => Promise<T | void | typeof NOT_SAVED>;
  /** 동시 수정으로 거절된 뒤 최신 값을 다시 불러온다. `version`이 있는 양식에 필요하다 (001 FR-022) */
  onReload?: () => Promise<T>;
  statusLabel?: (status: string) => string;
  /** 저장하지 않은 입력이 있을 때 나가면 묻는지 여부. 로그인처럼 저장할 내용이 없는 양식에서만 끈다 */
  warnOnLeave?: boolean;
  /** 창 안의 양식. 짧은 안내는 창 뒤에 가려지므로 저장 실패도 양식 안에 보인다 */
  inDialog?: boolean;
  className?: string;
  children: React.ReactNode;
};

/** 입력 오류, 서버 오류, 동시 수정, 이탈 경고를 함께 처리하는 양식 (001 FR-011, FR-012, FR-022) */
export function AppForm<T extends FieldValues>({
  schema,
  defaultValues,
  onSubmit,
  onReload,
  statusLabel,
  warnOnLeave = true,
  inDialog = false,
  className = 'flex flex-col gap-5',
  children,
}: AppFormProps<T>) {
  const [formErrors, setFormErrors] = useState<string[]>([]);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);
  const [reloading, setReloading] = useState(false);
  const showInForm = useCallback((message: string) => setFormErrors([message]), []);
  const showActionError = useActionError(inDialog ? showInForm : undefined);
  const id = useId();
  const form = useForm<T, unknown, T>({
    resolver: zodResolver(schema),
    defaultValues: defaultValues as DefaultValues<T>,
    // 칸을 벗어날 때 처음 검사하고, 그 뒤로는 고치는 대로 다시 검사
    mode: 'onTouched',
  });

  const submit = async (values: T, element: HTMLFormElement) => {
    setFormErrors([]);
    setConflict(null);
    const submitted = snapshot(form);
    try {
      const saved = await onSubmit(values, form);
      if (saved === NOT_SAVED) {
        return;
      }
      applySaved(form, saved ?? values, submitted);
    } catch (error) {
      if (isConflict(error)) {
        setConflict(error);
      } else if (errorKind(error) === 'message' && (error as ApiClientError).fieldErrors?.length) {
        showFieldErrors((error as ApiClientError).fieldErrors ?? [], element);
      } else {
        showActionError(error);
      }
    }
  };

  const showFieldErrors = (errors: { field: string; message: string }[], element: HTMLFormElement) => {
    const names = new Set<string>();
    const others: string[] = [];
    for (const { field, message } of errors) {
      // 서버는 schedules[0].startAt, react-hook-form은 schedules.0.startAt으로 적음
      const name = field.replace(/\[(\d+)\]/g, '.$1');
      if (get(form.getValues(), name) === undefined) {
        others.push(message);
      } else {
        names.add(name);
        form.setError(name as Path<T>, { type: 'server', message });
      }
    }
    setFormErrors(others);
    const inputs = [...element.querySelectorAll<HTMLElement>('[name]')];
    inputs.find((input) => names.has(input.getAttribute('name') ?? ''))?.focus();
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
      <form
        id={id}
        noValidate
        onSubmit={(event) => {
          const element = event.currentTarget;
          void form.handleSubmit((values) => submit(values, element))(event);
        }}
        className={className}
      >
        {conflict && (
          <ConflictNotice error={conflict} statusLabel={statusLabel} loading={reloading} onReload={reload} />
        )}
        {formErrors.length > 0 && (
          <div role="alert" className="flex items-start gap-2 rounded-control border border-error px-4 py-3 text-error">
            <CircleAlert aria-hidden className="size-5 shrink-0" />
            <ul>
              {formErrors.map((message) => (
                <li key={message}>{message}</li>
              ))}
            </ul>
          </div>
        )}
        <FormIdContext value={id}>{children}</FormIdContext>
      </form>
      <LeaveWarning dirty={warnOnLeave && form.formState.isDirty} />
    </FormProvider>
  );
}
