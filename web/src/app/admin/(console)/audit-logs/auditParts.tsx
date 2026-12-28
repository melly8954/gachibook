import type { components } from '@gachibook/api-types';
import { useQuery } from '@tanstack/react-query';

import { EmptyState } from '@/components/list/EmptyState';
import type { FilterField } from '@/components/list/FilterPanel';
import { apiFetch } from '@/lib/api/client';

type Schemas = components['schemas'];

export const ACTION_LOGS_API = '/api/admin/audit-logs';
export const FILTER_OPTIONS_API = `${ACTION_LOGS_API}/filter-options`;

export const PERIOD_FILTERS: FilterField[] = [
  { name: 'from', label: '시작일', type: 'date' },
  { name: 'to', label: '종료일', type: 'date' },
];

export const NO_LOGS = <EmptyState message="조건에 맞는 기록이 없습니다." />;

/** 회원의 활동명이나 이름과 번호. 정보가 지워졌으면 번호만 보인다 (012 screens 2장) */
export function memberLabel({ memberId, name, activityName }: Schemas['AuditMember']): string {
  const shown = activityName ?? name;
  return shown ? `${shown} (회원 ${memberId})` : `회원 ${memberId}`;
}

export const operatorLabel = (name: string, email: string) => `${name} (${email})`;

/** 운영자 조건 칸. 지난 기록을 찾을 수 있게 비활성 계정도 있다 */
export function useOperatorFilter(): FilterField {
  const { data } = useQuery({
    queryKey: [FILTER_OPTIONS_API],
    queryFn: () => apiFetch<Schemas['AuditFilterOptions']>(FILTER_OPTIONS_API),
  });
  return {
    name: 'operatorId',
    label: '운영자',
    options: (data?.operators ?? []).map(({ id, name, email, active }) => ({
      value: String(id),
      label: operatorLabel(name, active ? email : `${email}, 비활성`),
    })),
  };
}
