'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { Photo } from '@/components/display/Photo';
import { PROGRAM_TONES } from '@/components/display/programStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { Tabs } from '@/components/list/Tabs';
import { TruncatedText } from '@/components/list/TruncatedText';
import { ADMIN_PROGRAMS_API, adminProgramPath } from '@/lib/admin/operations';
import { apiFetch } from '@/lib/api/client';
import { guestLabel } from '@/lib/host/bookings';
import { GUEST_VISIBILITY_LABELS } from '@/lib/host/programs';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type Schemas = components['schemas'];
type Program = Schemas['AdminProgramItem'];

const OPTIONS_API = `${ADMIN_PROGRAMS_API}/filter-options`;
const TABS = { OPERATING: '운영 중', DELETED: '삭제됨' };
type Tab = keyof typeof TABS;

const CONDITIONS = ['activityName', 'status', 'categoryId', 'title', 'createdFrom', 'createdTo'];
const SPEC: ListSpec = {
  filters: ['tab', ...CONDITIONS],
  sorts: [{ value: 'createdAt,desc', label: '등록일 최신순' }],
};

const tabOf = (search: unknown) => new URLSearchParams(String(search)).get('tab');

/** A-10 프로그램 목록 (011 FR-001) */
export default function Page() {
  return (
    <>
      <PageHeader title="프로그램" crumb="백오피스" />
      <Suspense>
        <ProgramList />
      </Suspense>
    </>
  );
}

function ProgramList() {
  const list = useListParams(SPEC);
  const { tab: tabInAddress, ...conditions } = list.params.filters;
  const tab: Tab = tabInAddress === 'DELETED' ? 'DELETED' : 'OPERATING';
  // 탭은 조건이 아니므로, 적용 중인 조건에 넣지 않고 초기화해도 남김
  const control = {
    ...list,
    params: { ...list.params, filters: conditions },
    resetFilters: () => list.setFilters(Object.fromEntries(CONDITIONS.map((name) => [name, '']))),
  };
  const search = toApiQuery({ ...list.params, filters: { ...conditions, tab } });
  const query = useQuery({
    queryKey: [ADMIN_PROGRAMS_API, search],
    queryFn: () => apiFetch<PagedResult<Program>>(`${ADMIN_PROGRAMS_API}?${search}`),
    // 탭을 바꿨을 때 다른 탭의 프로그램을 보이지 않음
    placeholderData: (previous, previousQuery) =>
      tabOf(previousQuery?.queryKey[1]) === tab ? keepPreviousData(previous) : undefined,
  });
  return (
    <>
      <Tabs
        label="프로그램 구분"
        tabs={TABS}
        current={tab}
        onChange={(next) => list.setFilters({ tab: next === 'OPERATING' ? '' : next })}
      />
      <PagedList
        caption={`${TABS[tab]} 프로그램`}
        control={control}
        query={query}
        filters={[
          { name: 'activityName', label: '호스트', placeholder: '활동명' },
          { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.program) },
          { name: 'categoryId', label: '카테고리', options: useCategoryOptions(conditions.categoryId) },
          { name: 'title', label: '제목', placeholder: '검색어' },
          { name: 'createdFrom', label: '등록일 시작', type: 'date' },
          { name: 'createdTo', label: '등록일 끝', type: 'date' },
        ]}
        rowKey={({ id }) => id}
        columns={[
          {
            key: 'title',
            header: '프로그램',
            render: ({ id, title, coverImageUrl }) => (
              <span className="flex items-center gap-2.5">
                <Photo src={coverImageUrl} alt="대표 사진" lazy className="size-9 shrink-0 rounded-admin-control" />
                <TruncatedText text={title} href={adminProgramPath(id)} />
              </span>
            ),
          },
          { key: 'host', header: '호스트', text: ({ hostActivityName }) => guestLabel(hostActivityName) },
          {
            key: 'category',
            header: '카테고리',
            text: ({ categoryName, categoryHidden }) =>
              categoryName ? categoryLabel({ name: categoryName, hidden: categoryHidden }) : '-',
          },
          {
            key: 'status',
            header: '상태',
            render: ({ status }) => <StatusBadge tone={PROGRAM_TONES[status]} label={STATUS_LABELS.program[status]} />,
          },
          {
            key: 'guestVisibility',
            header: '손님 화면',
            render: ({ guestVisibility }) =>
              guestVisibility ? GUEST_VISIBILITY_LABELS[guestVisibility] : '손님에게 안 보임',
          },
          { key: 'createdAt', header: '등록일', render: ({ createdAt }) => formatAdminDateTime(createdAt).split(' ')[0] },
          ...(tab === 'DELETED'
            ? [
                {
                  key: 'deletedAt',
                  header: '삭제 시각',
                  render: ({ deletedAt }: Program) => deletedAt && formatAdminDateTime(deletedAt),
                },
              ]
            : []),
        ]}
        empty={
          <EmptyState
            message={
              Object.keys(conditions).length > 0
                ? '조건에 맞는 프로그램이 없습니다.'
                : `${tab === 'DELETED' ? '삭제된' : '등록된'} 프로그램이 없습니다.`
            }
          />
        }
      />
    </>
  );
}

const categoryLabel = ({ name, hidden }: Pick<Schemas['ProgramCategory'], 'name' | 'hidden'>) =>
  hidden ? `${name} (숨김)` : name;

function useCategoryOptions(chosen: string | undefined) {
  const { data } = useQuery({
    queryKey: [OPTIONS_API],
    queryFn: () => apiFetch<Schemas['AdminProgramFilterOptions']>(OPTIONS_API),
  });
  return (
    data?.categories.map((category) => ({ value: String(category.id), label: categoryLabel(category) })) ??
    // 이름을 읽기 전에도 적용 중인 조건이 풀리지 않게 둠
    (chosen ? [{ value: chosen, label: '고른 카테고리' }] : [])
  );
}
