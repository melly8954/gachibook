'use client';

import { useId } from 'react';
import { useController } from 'react-hook-form';

import { useArea } from '@/lib/area/AreaProvider';

import { FieldError } from './fields';

type SegmentFieldProps = {
  name: string;
  label: string;
  /** 값과 이름 */
  options: Record<string, string>;
  required?: boolean;
  disabled?: boolean;
  hint?: string;
  /** 관리 화면에서의 폭 */
  className?: string;
};

/** 몇 개 가운데 하나를 고르는 칸. 고르지 않은 값은 빈 글이다 */
export function SegmentField({ name, label, options, required, disabled, hint, className = '' }: SegmentFieldProps) {
  const { isManage } = useArea();
  const id = useId();
  const { field, fieldState } = useController({ name });
  const error = fieldState.error?.message;
  const describedBy = [error && `${id}-error`, hint && `${id}-hint`].filter(Boolean).join(' ');
  return (
    <fieldset aria-describedby={describedBy || undefined} className="flex min-w-0 flex-col">
      <legend className="mb-1.5 font-bold">
        {label}
        {required && (
          <span aria-hidden className="ml-1 text-primary">
            *
          </span>
        )}
      </legend>
      <div
        className={`flex overflow-hidden border ${error ? 'border-error' : 'border-input-border'} ${isManage ? `h-9 rounded-admin-control ${className}` : 'h-12 rounded-control'}`}
      >
        {Object.entries(options).map(([value, optionLabel], index) => (
          <label
            key={value}
            className="flex flex-1 cursor-pointer items-center justify-center font-bold text-text-muted has-checked:bg-selected has-checked:text-selected-text has-disabled:cursor-default has-disabled:not-has-checked:text-text-disabled has-focus-visible:outline-2 has-focus-visible:-outline-offset-2 has-focus-visible:outline-primary"
          >
            <input
              ref={index === 0 ? field.ref : undefined}
              type="radio"
              name={name}
              value={value}
              checked={field.value === value}
              disabled={disabled}
              onChange={() => field.onChange(value)}
              onBlur={field.onBlur}
              className="sr-only"
            />
            {optionLabel}
          </label>
        ))}
      </div>
      {(error || hint) && (
        <div className="mt-1.5 flex flex-col gap-1.5">
          {error && <FieldError id={`${id}-error`}>{error}</FieldError>}
          {hint && (
            <p id={`${id}-hint`} className={`text-text-muted ${isManage ? 'text-admin-caption' : 'text-caption'}`}>
              {hint}
            </p>
          )}
        </div>
      )}
    </fieldset>
  );
}
