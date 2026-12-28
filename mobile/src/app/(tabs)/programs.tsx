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
import { useLocalSearchParams, useRouter } from 'expo-router';
import SearchX from 'lucide-react-native/icons/search-x';
import { useEffect, useRef, useState } from 'react';
import { View } from 'react-native';

import { Screen } from '@/components/layout/Screen';
import { AppliedConditions } from '@/components/list/AppliedConditions';
import { Chip } from '@/components/list/Chip';
import { CursorList, type CursorPage } from '@/components/list/CursorList';
import { EmptyState } from '@/components/list/EmptyState';
import { RadioList } from '@/components/list/OptionList';
import { ProgramCard } from '@/components/program/ProgramCard';
import { ProgramFilters } from '@/components/program/ProgramFilters';
import { SearchBox } from '@/components/program/SearchBox';
import { Button } from '@/components/ui/Button';
import { Sheet } from '@/components/ui/Sheet';
import { apiFetch } from '@/lib/api/client';
import { useHostById } from '@/lib/program/programHosts';

type Schemas = components['schemas'];
type RouteParams = Record<string, string | string[] | undefined>;

const PROGRAMS_API = '/api/programs';

const useOptions = <T,>(api: string) => useQuery({ queryKey: [api], queryFn: () => apiFetch<T>(api) });

/** 경로의 조건. 이름과 값은 웹 주소와 같다 (007 research R10) */
const fromRoute = (params: RouteParams) =>
  parseConditions(
    new URLSearchParams(
      Object.entries(params).flatMap(([name, value]) => [value ?? []].flat().map((one) => [name, one])),
    ),
  );

/** 빠진 조건은 경로에서 지워지게 undefined로 적는다 */
function toRoute(conditions: ProgramConditions): RouteParams {
  const search = new URLSearchParams(toSearch(conditions));
  return Object.fromEntries(
    Object.keys(conditions).map((name) => {
      const values = search.getAll(name);
      return [name, values.length > 1 ? values : values[0]];
    }),
  );
}

/** C-02 프로그램 목록·검색 (007 FR-001, FR-004) */
export default function ProgramsScreen() {
  const router = useRouter();
  const options = {
    categories: useOptions<Schemas['PublicCategoryList']>('/api/categories'),
    regions: useOptions<Schemas['ProgramRegionList']>('/api/program-regions'),
    priceRanges: useOptions<Schemas['PublicPriceRangeList']>('/api/price-ranges'),
  };
  const inRoute = fromRoute(useLocalSearchParams());
  const known = {
    hosts: useHostById(inRoute.hostId),
    categories: options.categories.data?.items,
    regions: options.regions.data?.items,
    priceRanges: options.priceRanges.data?.items,
  };
  const conditions = dropUnknown(inRoute, known);
  const search = toSearch(conditions);
  const hasUnknown = conditions !== inRoute;
  // 잇달아 고친 조건이 사라지지 않게, 경로가 바뀌기 전에도 마지막에 고친 값을 이어서 고침
  const latest = useRef(conditions);
  useEffect(() => {
    latest.current = conditions;
    if (hasUnknown) {
      router.setParams(toRoute(conditions));
    }
    // 조건은 그릴 때마다 새 객체라 글로 바꾼 값으로 견줌
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search, hasUnknown, router]);

  const update = (next: ProgramConditions) => {
    latest.current = next;
    router.setParams(toRoute(next));
  };
  const change = (changes: ConditionChanges) => update(changeConditions(latest.current, changes));
  const reset = () => update(resetConditions(latest.current));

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
    <Screen tab title="검색" scroll={false}>
      <View className="gap-1 px-4 pt-4">
        <SearchBox
          // 조건을 해제하면 칸의 값도 다시 채움
          key={conditions.keyword}
          keyword={conditions.keyword}
          onSearch={(keyword) => change({ keyword })}
        />
        <ProgramFilters conditions={conditions} options={options} onChange={change} />
      </View>
      <View className="flex-1">
        <CursorList
          // 조건이 바뀌면 목록의 처음부터 보임
          key={search}
          query={query}
          itemKey={(program) => String(program.id)}
          header={(total) => (
            <AppliedConditions
              conditions={appliedConditions(conditions, known, change)}
              onReset={isFiltered ? reset : undefined}
              totalElements={total}
            >
              {total > 0 && <SortMenu value={conditions.sort} onChange={(sort) => change({ sort })} />}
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
                action={<Button onPress={reset}>조건 초기화</Button>}
              />
            ) : (
              <EmptyState message="아직 등록된 프로그램이 없어요." />
            )
          }
        />
      </View>
    </Screen>
  );
}

type Sort = ProgramConditions['sort'];

function SortMenu({ value, onChange }: { value: Sort; onChange: (sort: Sort) => void }) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <Chip opensMenu selected={false} onPress={() => setOpen(true)}>
        {PROGRAM_SORTS.find((sort) => sort.value === value)?.label ?? '정렬'}
      </Chip>
      <Sheet open={open} title="정렬" onClose={() => setOpen(false)}>
        <RadioList
          options={PROGRAM_SORTS}
          selected={value}
          onChange={(sort) => {
            setOpen(false);
            onChange(sort);
          }}
        />
      </Sheet>
    </>
  );
}
