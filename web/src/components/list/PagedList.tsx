'use client';

import type { UseQueryResult } from '@tanstack/react-query';
import { useEffect } from 'react';

import { Select } from '@/components/form/Select';
import { filterValue, isInitialFilters, PAGE_SIZES } from '@/lib/list/listParams';
import { useListReturn } from '@/lib/list/listReturn';
import type { ListParamsControl } from '@/lib/list/useListParams';

import { AppliedConditions, type AppliedCondition } from './AppliedConditions';
import { DataTable, type Column, type Expansion, type Selection } from './DataTable';
import { FilterPanel, type FilterField } from './FilterPanel';
import { Pagination } from './Pagination';
import { QueryView } from './QueryView';

export type PagedResult<T> = { items: T[]; page: number; size: number; totalElements: number; totalPages: number };

type PagedListProps<T> = {
  caption: string;
  control: ListParamsControl;
  /** "검색" 버튼으로 적용하는 조건 칸. 비어 있으면 두지 않는다 */
  filters?: FilterField[];
  /** 고르는 즉시 적용하는 조건 표와 적용 중인 조건. `filters` 대신 쓴다 (ui-design 8장 "펼친 조건 표") */
  panel?: { table: React.ReactNode; conditions: AppliedCondition[] };
  query: UseQueryResult<PagedResult<T>>;
  empty: React.ReactNode;
} & (
  | {
      columns: Column<T>[];
      rowKey: (row: T) => React.Key;
      /** 여러 건 고르기 */
      selection?: Selection<T>;
      /** 행 펼치기 */
      expansion?: Expansion<T>;
    }
  /** 표 대신 그릴 목록 */
  | { renderItems: (items: T[]) => React.ReactNode }
);

/** 페이지 번호로 나누는 관리 목록. 조건, 정렬, 페이지는 주소에 담긴다 (001 FR-007, FR-008, FR-018, FR-019) */
export function PagedList<T>({ caption, control, filters = [], panel, query, empty, ...content }: PagedListProps<T>) {
  const { params, spec, setPage, setSize, setSort, setFilters, resetFilters } = control;

  useListReturn(query.data !== undefined);

  // 마지막 페이지의 항목이 모두 지워졌으면 남은 마지막 페이지로 옮김
  const lastPage = query.isPlaceholderData ? undefined : query.data?.totalPages;
  useEffect(() => {
    if (lastPage && params.page > lastPage) {
      setPage(lastPage);
    }
  });

  const chosen = filters.flatMap(({ name, label, options, alwaysChosen, conditionLabel = label }) => {
    const value = filterValue(params, name, spec);
    if (!value || alwaysChosen) {
      return [];
    }
    const valueLabel = options?.find((option) => option.value === value)?.label ?? value;
    return [{ label: `${conditionLabel}: ${valueLabel}`, onRemove: () => setFilters({ [name]: '' }) }];
  });

  return (
    <>
      {panel?.table}
      {filters.length > 0 && <FilterPanel control={control} fields={filters} />}
      <QueryView query={query}>
        {(result) => (
          <>
            <AppliedConditions
              conditions={panel?.conditions ?? chosen}
              // 조건 칸이 없는 목록의 값은 탭처럼 화면이 직접 바꾸는 것이라 초기화할 조건이 아님
              onReset={(filters.length === 0 && !panel) || isInitialFilters(params, spec) ? undefined : resetFilters}
              totalElements={result.totalElements}
              sortLabel={spec.sorts.find(({ value }) => value === params.sort)?.label ?? ''}
            >
              {/* 정렬이 하나뿐이면 고를 것이 없음 */}
              {spec.sorts.length > 1 && (
                <span className="w-40">
                  <Select
                    aria-label="정렬"
                    value={params.sort}
                    onChange={(event) => setSort(event.target.value)}
                  >
                    {spec.sorts.map(({ value, label }) => (
                      <option key={value} value={value}>
                        {label}
                      </option>
                    ))}
                  </Select>
                </span>
              )}
            </AppliedConditions>
            <div
              aria-busy={query.isPlaceholderData}
              className="overflow-hidden rounded-admin-card border border-divider bg-card aria-busy:opacity-60"
            >
              {result.items.length === 0 ? (
                empty
              ) : 'renderItems' in content ? (
                content.renderItems(result.items)
              ) : (
                <DataTable caption={caption} rows={result.items} {...content} />
              )}
              {result.totalPages > 0 && (
                <div className="flex items-center justify-between border-t border-divider px-4 py-3">
                  <label className="flex items-center gap-2 whitespace-nowrap text-text-muted">
                    한 번에 보기
                    <Select
                      value={params.size}
                      onChange={(event) => setSize(Number(event.target.value))}
                        >
                      {PAGE_SIZES.map((size) => (
                        <option key={size} value={size}>
                          {size}개
                        </option>
                      ))}
                    </Select>
                  </label>
                  <Pagination page={params.page} totalPages={result.totalPages} onChange={setPage} />
                </div>
              )}
            </div>
          </>
        )}
      </QueryView>
    </>
  );
}
