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

function useField({ name, required, hint }: FieldProps) {
  const id = useId();
  const { register, getFieldState, formState } = useFormContext();
  const error = getFieldState(name, formState).error?.message;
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
      {error && (
        <p id={`${id}-error`} className={`flex items-center gap-1 text-error ${caption}`}>
          <CircleAlert aria-hidden className="size-4 shrink-0" />
          {error}
        </p>
      )}
      {hint && (
        <p id={`${id}-hint`} className={`text-text-muted ${caption}`}>
          {hint}
        </p>
      )}
    </div>
  );
}

type Native<Tag extends 'input' | 'textarea' | 'select'> = Omit<React.ComponentProps<Tag>, 'name' | 'required' | 'id'>;

/** 한 줄 입력 칸 */
export function TextField({ name, label, required, hint, ...input }: FieldProps & Native<'input'>) {
  const { isManage } = useArea();
  const field = { name, label, required, hint };
  const { id, error, control } = useField(field);
  return (
    <FieldFrame {...field} id={id} error={error}>
      <input type="text" {...input} {...control} className={controlClass(isManage)} />
    </FieldFrame>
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
