import type { components } from '@gachibook/api-types';

type Role = components['schemas']['MyAccount']['roles'][number];

/** 운영자의 역할. 서버의 역할 가운데 운영자 계정에 지정할 수 있는 것 (002 FR-001) */
export const OPERATOR_ROLES = [
  { value: 'SUPER_ADMIN', label: '최고 관리자' },
  { value: 'OPERATIONS', label: '운영 담당' },
  { value: 'CONTENT', label: '콘텐츠 담당' },
] as const satisfies { value: Role; label: string }[];

export type OperatorRole = (typeof OPERATOR_ROLES)[number]['value'];

/** 가진 역할을 정해진 순서로 고른다 */
export const operatorRoles = (roles: readonly Role[]): OperatorRole[] =>
  OPERATOR_ROLES.map(({ value }) => value).filter((value) => roles.includes(value));

/** 가진 역할을 모두 적은 이름. 예: 운영 담당, 콘텐츠 담당 */
export const roleNames = (roles: readonly Role[]): string =>
  OPERATOR_ROLES.filter(({ value }) => roles.includes(value))
    .map(({ label }) => label)
    .join(', ');
