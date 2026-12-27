'use client';

import { formatEdit, type InputFormat } from '@gachibook/shared';
import { CircleAlert, Eye, EyeOff } from 'lucide-react';
import { useId, useState } from 'react';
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
      <label id={`${id}-label`} htmlFor={id} className="font-bold">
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
    /** 입력하는 동안 맞출 모양 (ui-design 8장 "입력 중 서식") */
    format?: InputFormat;
  };

type Native<Tag extends 'input' | 'textarea' | 'select'> = Omit<React.ComponentProps<Tag>, 'name' | 'required' | 'id'>;

/** 고친 글자를 서식에 맞추고 커서를 고치던 자리에 둠 */
function applyFormat(input: HTMLInputElement, format: InputFormat, deletedForward: boolean) {
  const caret = input.selectionStart ?? input.value.length;
  const next = formatEdit(format, input.value, caret);
  if (next.text === input.value) {
    return;
  }
  input.value = next.text;
  // Delete로 하이픈이나 쉼표만 지웠으면 그 뒤로 넘겨 이어서 지울 수 있게 함
  const at = next.caret + (deletedForward && /\D/.test(next.text[next.caret] ?? '') ? 1 : 0);
  input.setSelectionRange(at, at);
}

/** 한 줄 입력 칸. 비밀번호 칸이면 보기 버튼이 함께 나온다 */
export function TextField({
  name,
  label,
  required,
  hint,
  error: ownError,
  action,
  format,
  type = 'text',
  onChange,
  ...input
}: TextFieldProps) {
  const { isManage } = useArea();
  const [revealed, setRevealed] = useState(false);
  const field = { name, label, required, hint };
  const { id, error, control } = useField(field, ownError);
  const isPassword = type === 'password';
  const describedBy = [control['aria-describedby'], format === 'amount' && `${id}-unit`].filter(Boolean).join(' ');
  const inside = isPassword ? (isManage ? 'pr-9' : 'pr-12') : format === 'amount' ? (isManage ? 'pr-9' : 'pr-11') : '';
  const RevealIcon = revealed ? EyeOff : Eye;
  return (
    <FieldFrame {...field} id={id} error={error}>
      {/* 버튼이 생기고 사라져도 입력 칸이 새로 만들어져 초점을 잃지 않게 늘 같은 틀에 둠 */}
      <div className="flex gap-2">
        <div className="relative min-w-0 flex-1">
          <input
            inputMode={format && 'numeric'}
            {...input}
            {...control}
            aria-describedby={describedBy || undefined}
            type={isPassword && revealed ? 'text' : type}
            onChange={(event) => {
              const { isComposing, inputType } = event.nativeEvent as InputEvent;
              // 한글을 조합하는 중에 값을 바꾸면 글자가 겹쳐 들어가므로 조합이 끝난 뒤에 맞춤
              if (format && !isComposing) {
                applyFormat(event.target, format, inputType === 'deleteContentForward');
              }
              void control.onChange(event);
              onChange?.(event);
            }}
            onCompositionEnd={(event) => {
              if (format) {
                applyFormat(event.currentTarget, format, false);
                void control.onChange({ type: 'change', target: event.currentTarget });
              }
            }}
            // Edge가 스스로 넣는 보기 버튼과 겹치지 않게 함
            className={`${controlClass(isManage)} ${inside} [&::-ms-reveal]:hidden`}
          />
          {format === 'amount' && (
            <span
              id={`${id}-unit`}
              className={`pointer-events-none absolute inset-y-0 right-0 flex items-center text-text-muted ${isManage ? 'pr-3' : 'pr-4'}`}
            >
              원
            </span>
          )}
          {isPassword && (
            <button
              type="button"
              // 이름에 "비밀번호"를 넣으면 같은 이름의 칸과 헷갈리므로 칸 이름은 설명으로 읽어 줌
              aria-label={revealed ? '입력한 내용 가리기' : '입력한 내용 보기'}
              aria-describedby={`${id}-label`}
              // 누르는 동안에도 초점과 커서가 입력 칸에 남게 함
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => setRevealed(!revealed)}
              className={`absolute inset-y-0 right-0 flex items-center justify-center text-text-muted ${isManage ? 'w-9 rounded-admin-control' : 'w-12 rounded-control'}`}
            >
              <RevealIcon aria-hidden className="size-5" />
            </button>
          )}
        </div>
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
  hint,
  action,
}: FieldProps & {
  /** 줄 오른쪽 끝의 링크 */
  action?: React.ReactNode;
}) {
  const { isManage } = useArea();
  const { id, error, control } = useField({ name, label, required, hint });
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
      {hint && (
        <p id={`${id}-hint`} className={`text-text-muted ${isManage ? 'text-admin-caption' : 'text-caption'}`}>
          {hint}
        </p>
      )}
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
export function SelectField({ name, label, required, hint, children, onChange, ...input }: FieldProps & Native<'select'>) {
  const field = { name, label, required, hint };
  const { id, error, control } = useField(field);
  return (
    <FieldFrame {...field} id={id} error={error}>
      <Select
        {...input}
        {...control}
        onChange={(event) => {
          void control.onChange(event);
          onChange?.(event);
        }}
      >
        {children}
      </Select>
    </FieldFrame>
  );
}
