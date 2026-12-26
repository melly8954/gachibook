'use client';

import { CircleAlert } from 'lucide-react';
import { useId } from 'react';
import { useFormContext } from 'react-hook-form';

import { useArea } from '@/lib/area/AreaProvider';

import { controlClass } from './fieldStyle';
import { Select } from './Select';

type FieldProps = {
  name: string;
  label: string;
  required?: boolean;
  /** 칸 아래의 도움말 */
  hint?: string;
};

function useField({ name, required, hint }: FieldProps, ownError?: string) {
  const id = useId();
  const { register, getFieldState, formState } = useFormContext();
  const error = ownError ?? getFieldState(name, formState).error?.message;
  const describedBy = [error && `${id}-error`, hint && `${id}-hint`].filter(Boolean).join(' ');
  return {
    id,
    error,
    control: {
      ...register(name),
      id,
      'aria-required': required || undefined,
      'aria-invalid': error ? true : undefined,
      'aria-describedby': describedBy || undefined,
    },
  };
}

/** 칸 아래의 오류 문구 */
export function FieldError({ id, children }: { id: string; children: React.ReactNode }) {
  const { isManage } = useArea();
  return (
    <p id={id} className={`flex items-center gap-1 text-error ${isManage ? 'text-admin-caption' : 'text-caption'}`}>
      <CircleAlert aria-hidden className="size-4 shrink-0" />
      {children}
    </p>
  );
}

function FieldFrame({
  id,
  label,
  required,
  hint,
  error,
  children,
}: FieldProps & { id: string; error?: string; children: React.ReactNode }) {
  const { isManage } = useArea();
  const caption = isManage ? 'text-admin-caption' : 'text-caption';
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="font-bold">
        {label}
        {required && (
          <span aria-hidden className="ml-1 text-primary">
            *
          </span>
        )}
      </label>
      {children}
      {error && <FieldError id={`${id}-error`}>{error}</FieldError>}
      {hint && (
        <p id={`${id}-hint`} className={`text-text-muted ${caption}`}>
          {hint}
        </p>
      )}
    </div>
  );
}

type TextFieldProps = FieldProps &
  Native<'input'> & {
    /** 화면이 직접 정한 오류. 칸을 벗어나 다시 검사해도 남는다 */
    error?: string;
    /** 칸 오른쪽의 버튼 */
    action?: React.ReactNode;
  };

type Native<Tag extends 'input' | 'textarea' | 'select'> = Omit<React.ComponentProps<Tag>, 'name' | 'required' | 'id'>;

/** 한 줄 입력 칸 */
export function TextField({
  name,
  label,
  required,
  hint,
  error: ownError,
  action,
  onChange,
  ...input
}: TextFieldProps) {
  const { isManage } = useArea();
  const field = { name, label, required, hint };
  const { id, error, control } = useField(field, ownError);
  return (
    <FieldFrame {...field} id={id} error={error}>
      {/* 버튼이 생기고 사라져도 입력 칸이 새로 만들어져 초점을 잃지 않게 늘 같은 틀에 둠 */}
      <div className="flex gap-2">
        <input
          type="text"
          {...input}
          {...control}
          onChange={(event) => {
            void control.onChange(event);
            onChange?.(event);
          }}
          className={`min-w-0 ${controlClass(isManage)}`}
        />
        {action}
      </div>
    </FieldFrame>
  );
}

/** 체크 칸 하나. 동의처럼 켜고 끄는 값에 쓴다 */
export function CheckboxField({
  name,
  label,
  required,
  action,
}: FieldProps & {
  /** 줄 오른쪽 끝의 링크 */
  action?: React.ReactNode;
}) {
  const { isManage } = useArea();
  const { id, error, control } = useField({ name, label, required });
  return (
    <div>
      <div className={`flex items-center gap-3 ${isManage ? 'min-h-9' : 'min-h-12'}`}>
        <label className="flex flex-1 cursor-pointer items-center gap-2.5 self-stretch">
          <input type="checkbox" {...control} className="size-5 shrink-0 accent-primary" />
          <span>
            {label}
            {required && <span className="text-text-muted"> (필수)</span>}
          </span>
        </label>
        {action}
      </div>
      {error && <FieldError id={`${id}-error`}>{error}</FieldError>}
    </div>
  );
}

/** 여러 줄 입력 칸 */
export function TextAreaField({ name, label, required, hint, ...input }: FieldProps & Native<'textarea'>) {
  const { isManage } = useArea();
  const field = { name, label, required, hint };
  const { id, error, control } = useField(field);
  return (
    <FieldFrame {...field} id={id} error={error}>
      <textarea {...input} {...control} className={controlClass(isManage, true)} />
    </FieldFrame>
  );
}

/** 고르기 칸. `children`에 option을 둔다 */
export function SelectField({ name, label, required, hint, children, ...input }: FieldProps & Native<'select'>) {
  const field = { name, label, required, hint };
  const { id, error, control } = useField(field);
  return (
    <FieldFrame {...field} id={id} error={error}>
      <Select {...input} {...control}>
        {children}
      </Select>
    </FieldFrame>
  );
}
