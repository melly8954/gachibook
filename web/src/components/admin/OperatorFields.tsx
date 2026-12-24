'use client';

import { CircleAlert } from 'lucide-react';
import { useId } from 'react';
import { useController } from 'react-hook-form';
import { z } from 'zod';

import { OPERATOR_ROLES, operatorRoles, type OperatorRole } from '@/lib/admin/roles';

const NAME_MAX_LENGTH = 50;

/** 운영자 계정 양식의 이름과 역할 (002 A-24) */
export const operatorSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, '이름을 입력하십시오.')
    .max(NAME_MAX_LENGTH, `이름은 ${NAME_MAX_LENGTH}자까지 쓸 수 있습니다.`),
  roles: z
    .array(z.enum(OPERATOR_ROLES.map(({ value }) => value) as [OperatorRole, ...OperatorRole[]]))
    .min(1, '역할을 하나 이상 고르십시오.'),
});

/** 역할 체크박스. 최고 관리자를 고르면 나머지는 고를 수 없다 (002 FR-001, FR-002) */
export function RolesField({ disabledReason }: { disabledReason?: string }) {
  const id = useId();
  const { field, fieldState } = useController({ name: 'roles' });
  const { onChange, onBlur, ref, name } = field;
  const roles = field.value as OperatorRole[];
  const isSuperAdmin = roles.includes('SUPER_ADMIN');

  const toggle = (role: OperatorRole, checked: boolean) => {
    const others = role === 'SUPER_ADMIN' ? [] : roles.filter((owned) => owned !== role);
    onChange(operatorRoles(checked ? [...others, role] : others));
  };

  return (
    <fieldset aria-describedby={`${id}-error ${id}-hint`} className="flex flex-col gap-1.5">
      <legend className="mb-1.5 font-bold">
        역할
        <span aria-hidden className="ml-1 text-primary">
          *
        </span>
      </legend>
      <div className="flex gap-5">
        {OPERATOR_ROLES.map(({ value, label }, index) => (
          <label key={value} className="flex items-center gap-2 has-disabled:text-text-disabled">
            <input
              ref={index === 0 ? ref : undefined}
              type="checkbox"
              name={name}
              checked={roles.includes(value)}
              disabled={disabledReason !== undefined || (isSuperAdmin && value !== 'SUPER_ADMIN')}
              onChange={(event) => toggle(value, event.target.checked)}
              onBlur={onBlur}
              className="size-4 accent-primary"
            />
            {label}
          </label>
        ))}
      </div>
      <p id={`${id}-error`} className="flex items-center gap-1 text-admin-caption text-error empty:hidden">
        {fieldState.error && (
          <>
            <CircleAlert aria-hidden className="size-4 shrink-0" />
            {fieldState.error.message}
          </>
        )}
      </p>
      <p id={`${id}-hint`} className="text-admin-caption text-text-muted">
        {disabledReason ?? '운영 담당과 콘텐츠 담당은 함께 고를 수 있습니다. 역할 변경은 다음 요청부터 적용됩니다.'}
      </p>
    </fieldset>
  );
}
