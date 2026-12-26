'use client';

import type { components } from '@gachibook/api-types';
import { categoryOrder } from '@gachibook/shared';
import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { SearchX } from 'lucide-react';
import { useSearchParams } from 'next/navigation';
import { Suspense, useLayoutEffect } from 'react';

import { Select } from '@/components/form/Select';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { AppliedConditions } from '@/components/list/AppliedConditions';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { ProgramCard } from '@/components/program/ProgramCard';
import { ProgramFilters } from '@/components/program/ProgramFilters';
import { SearchBox } from '@/components/program/SearchBox';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { appliedConditions } from '@/lib/program/appliedConditions';
import {
  changeConditions,
  dropUnknown,
  parseConditions,
  PROGRAM_SORTS,
  resetConditions,
  toApiQuery,
  toSearch,
  type ProgramConditions,
} from '@/lib/program/searchParams';

type Schemas = components['schemas'];

const PROGRAMS_API = '/api/programs';

/** C-02 프로그램 목록·검색 (007 FR-001, FR-004) */
export default function Page() {
  return (
    <>
      <ScreenHeader title="검색" />
      <Suspense>
        <ProgramSearch />
      </Suspense>
    </>
  );
}

const useOptions = <T,>(api: string) => useQuery({ queryKey: [api], queryFn: () => apiFetch<T>(api) });

/** 방문 기록을 쌓지 않고 주소의 조건을 바꾼다 (007 research R10) */
function replaceSearch(conditions: ProgramConditions) {
  const search = toSearch(conditions);
  window.history.replaceState(null, '', search ? `?${search}` : window.location.pathname);
}

function ProgramSearch() {
  const options = {
    categories: useOptions<Schemas['PublicCategoryList']>('/api/categories'),
    regions: useOptions<Schemas['ProgramRegionList']>('/api/program-regions'),
    priceRanges: useOptions<Schemas['PublicPriceRangeList']>('/api/price-ranges'),
  };
  const known = {
    categories: options.categories.data?.items,
    regions: options.regions.data?.items,
    priceRanges: options.priceRanges.data?.items,
  };
  const inAddress = parseConditions(useSearchParams());
  const conditions = dropUnknown(inAddress, known);
  const search = toSearch(conditions);
  const hasUnknown = conditions !== inAddress;
  // 목록이 보던 자리를 저장할 주소를 읽기 전에 고침
  useLayoutEffect(() => {
    if (hasUnknown) {
      replaceSearch(conditions);
    }
  });

  const update = (next: (current: ProgramConditions) => ProgramConditions) => {
    // 잇달아 고친 조건이 사라지지 않게 화면이 다시 그려지기 전의 값도 주소에서 읽음
    replaceSearch(next(dropUnknown(parseConditions(new URLSearchParams(window.location.search)), known)));
    window.scrollTo(0, 0);
  };
  const change = (changes: Partial<ProgramConditions>) => update((current) => changeConditions(current, changes));
  const reset = () => update(resetConditions);

  const apiQuery = toApiQuery(conditions);
  const query = useInfiniteQuery({
    queryKey: [PROGRAMS_API, apiQuery],
    queryFn: ({ pageParam }) =>
      apiFetch<CursorPage<Schemas['ProgramCard']>>(
        `${PROGRAMS_API}?${apiQuery}${pageParam && `&cursor=${encodeURIComponent(pageParam)}`}`,
      ),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  const isFiltered = search !== toSearch(resetConditions(conditions));

  return (
    <>
      <div className="mb-4 flex flex-col gap-2">
        <div className="md:max-w-[560px]">
          <SearchBox keyword={conditions.keyword} onSearch={(keyword) => change({ keyword })} />
        </div>
        <ProgramFilters conditions={conditions} options={options} onChange={change} />
      </div>
      <CursorList
        key={search}
        query={query}
        itemKey={(program) => program.id}
        header={(total) => (
          <AppliedConditions
            conditions={appliedConditions(conditions, known, change)}
            onReset={isFiltered ? reset : undefined}
            totalElements={total}
            sortLabel={PROGRAM_SORTS.find(({ value }) => value === conditions.sort)?.label ?? ''}
          >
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
          </AppliedConditions>
        )}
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
