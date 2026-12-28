import { kstDateAfter } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import type { PagedResult } from '@/components/list/PagedList';
import { apiFetch } from '@/lib/api/client';
import { ALL, toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

export type AuditTab = 'ACTION' | 'ACCESS' | 'PURGE';

/**
 * 운영 기록 탭 하나의 조건과 목록 (012 screens 2장)
 *
 * @param conditions 기간 말고 그 탭에만 있는 조건
 */
export function useAuditList<T>(api: string, conditions: string[]) {
  // 보는 동안 날이 바뀌어도 조건이 저절로 바뀌지 않게 처음 한 번만 정함
  const [spec] = useState<ListSpec>(() => ({
    filters: ['tab', 'from', 'to', ...conditions],
    sorts: [{ value: 'createdAt,desc', label: '최신순' }],
    defaults: { from: kstDateAfter(-6), to: kstDateAfter(0) },
  }));
  const list = useListParams(spec);
  const filters = Object.fromEntries(Object.entries(list.params.filters).filter(([name]) => name !== 'tab'));
  // 탭은 조건이 아니므로, 적용 중인 조건에 넣지 않고 초기화해도 남김
  const control = {
    ...list,
    params: { ...list.params, filters },
    resetFilters: () =>
      list.setFilters(
        Object.fromEntries(['from', 'to', ...conditions].map((name) => [name, spec.defaults?.[name] ?? ''])),
      ),
  };
  // 비운 기간은 전체 기간이라 보내지 않음
  const sent = Object.fromEntries(Object.entries(filters).filter(([, value]) => value !== ALL));
  const search = toApiQuery({ ...list.params, filters: sent });
  const query = useQuery({
    queryKey: [api, search],
    queryFn: () => apiFetch<PagedResult<T>>(`${api}?${search}`),
    placeholderData: keepPreviousData,
  });
  return { control, query };
}
