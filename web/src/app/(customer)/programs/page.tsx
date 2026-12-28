'use client';

import type { components } from '@gachibook/api-types';
import {
  appliedConditions,
  categoryOrder,
  changeConditions,
  dropUnknown,
  parseConditions,
  PROGRAM_SORTS,
  resetConditions,
  toApiQuery,
  toSearch,
  type ConditionChanges,
  type ProgramConditions,
} from '@gachibook/shared';
import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { SearchX } from 'lucide-react';
import { useSearchParams } from 'next/navigation';
import { Suspense, useLayoutEffect } from 'react';

import { Select } from '@/components/form/Select';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { ListConditions, ResultCount } from '@/components/list/ListConditions';
import { ListSearchBox } from '@/components/program/ListSearchBox';
import { ProgramCard } from '@/components/program/ProgramCard';
import { CategoryChips, ProgramFilters } from '@/components/program/ProgramFilters';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useHostById } from '@/lib/program/programHosts';
import { programsUrl, replaceConditions } from '@/lib/program/programs';

type Schemas = components['schemas'];

const PROGRAMS_API = '/api/programs';
/** 넓은 화면이 4열이라 줄이 차게 부름 (001 FR-007) */
const PAGE_SIZE = 12;

/** C-02 프로그램 목록·검색 (007 FR-001, FR-004) */
export default function Page() {
  return (
    <>
      <ScreenHeader title="검색" wideTitle="프로그램" />
      <Suspense>
        <ProgramSearch />
      </Suspense>
    </>
  );
}

const useOptions = <T,>(api: string) => useQuery({ queryKey: [api], queryFn: () => apiFetch<T>(api) });

function ProgramSearch() {
  const options = {
    categories: useOptions<Schemas['PublicCategoryList']>('/api/categories'),
    regions: useOptions<Schemas['ProgramRegionList']>('/api/program-regions'),
    priceRanges: useOptions<Schemas['PublicPriceRangeList']>('/api/price-ranges'),
  };
  const inAddress = parseConditions(useSearchParams());
  const known = {
    hosts: useHostById(inAddress.hostId),
    categories: options.categories.data?.items,
    regions: options.regions.data?.items,
    priceRanges: options.priceRanges.data?.items,
  };
  const conditions = dropUnknown(inAddress, known);
  const search = toSearch(conditions);
  const hasUnknown = conditions !== inAddress;
  // 목록이 보던 자리를 저장할 주소를 읽기 전에 고침
  useLayoutEffect(() => {
    if (hasUnknown) {
      window.history.replaceState(null, '', programsUrl(conditions));
    }
  });

  const change = (changes: ConditionChanges) => replaceConditions((current) => changeConditions(current, changes));
  const reset = () => replaceConditions(resetConditions);

  const apiQuery = `${toApiQuery(conditions)}&size=${PAGE_SIZE}`;
  const query = useInfiniteQuery({
    queryKey: [PROGRAMS_API, apiQuery],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<Schemas['ProgramCard']>>(
        `${PROGRAMS_API}?${apiQuery}${pageParam && `&cursor=${encodeURIComponent(pageParam)}`}`,
      ),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  const total = query.data?.pages[0].totalElements ?? undefined;
  const isFiltered = search !== toSearch(resetConditions(conditions));

  return (
    <>
      {/* 넓은 화면은 상단 메뉴의 검색창을 씀 */}
      <div className="mb-2 md:hidden">
        <ListSearchBox />
      </div>
      <CategoryChips items={known.categories ?? []} selected={conditions.categoryId} onChange={change} />
      <div className="mt-2 mb-4 flex flex-wrap items-center gap-x-4 gap-y-2 md:mb-6">
        <div className="w-full min-w-0 md:w-auto md:flex-1">
          <ProgramFilters conditions={conditions} options={options} onChange={change} />
        </div>
        <div className="order-last flex min-h-12 w-full items-center justify-between gap-3 md:order-none md:w-auto">
          {total === undefined ? <span /> : <ResultCount value={total} />}
          {total !== 0 && (
            <span className="w-40">
              <Select
                aria-label="정렬"
                value={conditions.sort}
                onChange={(event) => change({ sort: event.target.value as ProgramConditions['sort'] })}
              >
                {PROGRAM_SORTS.map(({ value, label }) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </Select>
            </span>
          )}
        </div>
        <div className="w-full empty:hidden">
          <ListConditions
            // 접고 편 상태는 조건을 바꿔도 남고, 모두 지우면 처음으로 돌아감
            key={String(isFiltered)}
            conditions={appliedConditions(conditions, known, change)}
            onReset={isFiltered ? reset : undefined}
          />
        </div>
      </div>
      <CursorList
        key={search}
        query={query}
        itemKey={(program) => program.id}
        endText="모든 프로그램을 다 봤어요"
        listClass="grid gap-4 md:grid-cols-2 md:gap-6 min-[75rem]:grid-cols-4"
        renderItem={(program) => (
          <ProgramCard program={program} categoryOrder={categoryOrder(known.categories, program.category.id)} />
        )}
        empty={
          isFiltered ? (
            <EmptyState
              icon={SearchX}
              message="조건에 맞는 프로그램이 없어요. 조건을 바꿔 보세요."
              action={<Button onClick={reset}>조건 초기화</Button>}
            />
          ) : (
            <EmptyState message="아직 등록된 프로그램이 없어요." />
          )
        }
      />
    </>
  );
}
