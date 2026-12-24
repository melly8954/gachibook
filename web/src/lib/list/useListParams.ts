'use client';

import { useSearchParams } from 'next/navigation';

import { parseListParams, toListSearch, type ListParams, type ListSpec } from './listParams';

/**
 * 주소 쿼리에 담긴 관리 목록의 조건. 조건, 정렬, 크기를 바꾸면 첫 페이지부터 보인다 (001 FR-008, FR-018)
 *
 * 화면마다 이 훅을 쓰는 부품을 `<Suspense>`로 감싼다. 레이아웃에서 감싸면 없는 주소의 응답이 404가 아니라 200이 된다.
 */
export function useListParams(spec: ListSpec) {
  const params = parseListParams(useSearchParams(), spec);

  const change = (update: (current: ListParams) => Partial<ListParams>) => {
    // 라우터 이동은 주소가 늦게 바뀌어, 잇달아 고친 조건이 사라질 수 있음. 주소를 바로 바꾸고 바로 읽음
    const current = parseListParams(new URLSearchParams(window.location.search), spec);
    const search = toListSearch({ ...current, page: 1, ...update(current) }, spec);
    window.history.pushState(null, '', search ? `?${search}` : window.location.pathname);
  };

  return {
    spec,
    params,
    setPage: (page: number) => change(() => ({ page })),
    setSize: (size: number) => change(() => ({ size })),
    setSort: (sort: string) => change(() => ({ sort })),
    /** 넘긴 조건만 바꾼다. 빈 값이면 그 조건을 뺀다 */
    setFilters: (filters: Record<string, string>) =>
      change((current) => ({
        filters: Object.fromEntries(Object.entries({ ...current.filters, ...filters }).filter(([, value]) => value)),
      })),
    resetFilters: () => change(() => ({ filters: {} })),
  };
}

export type ListParamsControl = ReturnType<typeof useListParams>;
