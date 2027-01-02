'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatPhone, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { TriangleAlert } from 'lucide-react';
import { useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useState } from 'react';

import { BookingBadge } from '@/components/booking/BookingBadge';
import { LeaveScope } from '@/components/form/LeaveScope';
import { PeriodCondition, periodConditions } from '@/components/host/PeriodCondition';
import { BOOKING_ACTIONS, useBookingActions } from '@/components/host/useBookingActions';
import { PageHeader } from '@/components/layout/PageHeader';
import {
  ChipCondition,
  chipConditions,
  ConditionRow,
  ConditionSelect,
  ConditionTable,
  SearchCondition,
} from '@/components/list/ConditionTable';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { RowMenu } from '@/components/list/RowMenu';
import { Skeleton } from '@/components/list/Skeleton';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import {
  guestLabel,
  HOST_BOOKINGS_API,
  hostBookingPath,
  PENDING_BOOKINGS_API,
  scheduleLabel,
} from '@/lib/host/bookings';
import { ALL, isInitialFilters, toApiQuery, type ListParams, type ListSpec, type SortOption } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type Schemas = components['schemas'];
type Booking = Schemas['HostBookingItem'];

const OPTIONS_API = `${HOST_BOOKINGS_API}/filter-options`;
const BY_FIRST_SESSION: SortOption = { value: 'firstSessionStartAt,asc', label: '첫 회차 가까운 순' };
const BY_REQUESTED_AT: SortOption = { value: 'requestedAt,desc', label: '신청 시각 최신순' };

const BY_REQUESTED_AT_ASC: SortOption = { value: 'requestedAt,asc', label: '신청 시각 오래된순' };
const BY_REJECT_DUE_AT: SortOption = { value: 'rejectDueAt,asc', label: '처리 기한 가까운 순' };

/** 상태 조건마다 처음 정렬이 다르다 (008 contracts/booking-api.md 2장) */
const specOf = (openedWithPending: boolean, statusInAddress: string): ListSpec => {
  const status = openedWithPending ? 'REQUESTED' : ALL;
  return {
    filters: ['programId', 'scheduleId', 'status', 'dateBasis', 'from', 'to', 'q'],
    multiple: ['status'],
    sorts:
      (statusInAddress || status) === 'REQUESTED'
        ? [BY_FIRST_SESSION, BY_REQUESTED_AT, BY_REQUESTED_AT_ASC, BY_REJECT_DUE_AT]
        : [BY_REQUESTED_AT, BY_REQUESTED_AT_ASC, BY_FIRST_SESSION, BY_REJECT_DUE_AT],
    defaults: { status, dateBasis: 'FIRST_SESSION' },
  };
};

function toBookingQuery(params: ListParams): string {
  const { status, dateBasis, ...filters } = params.filters;
  return toApiQuery(
    {
      ...params,
      filters: {
        ...filters,
        ...(status !== ALL && { status }),
        // 기간 없이 기준만 고른 것은 조건이 아님
        ...((filters.from || filters.to) && { dateBasis }),
      },
    },
    { multiple: ['status'] },
  );
}

/** H-07 예약 목록 (008 FR-004, 009 FR-003) */
export default function Page() {
  return (
    <LeaveScope>
      <Suspense>
        <Bookings />
      </Suspense>
    </LeaveScope>
  );
}

function Bookings() {
  const { data, isFetchedAfterMount } = useQuery({
    queryKey: [PENDING_BOOKINGS_API],
    queryFn: () => apiFetch<Schemas['PendingCount']>(PENDING_BOOKINGS_API),
  });
  // 처음 조건을 정하려면 지금의 대기 건수가 있어야 함. 읽지 못했으면 전체를 보임
  if (!isFetchedAfterMount) {
    return (
      <>
        <Header />
        <Skeleton />
      </>
    );
  }
  return <BookingList pendingCount={data?.count ?? 0} />;
}

const Header = ({ children }: { children?: React.ReactNode }) => (
  <PageHeader title="예약 관리" crumb="호스트 센터" actions={children} />
);

const confirmedMessage = ({ confirmedCount, skippedCount }: Schemas['BulkConfirmResult']) =>
  [
    confirmedCount > 0 && `${confirmedCount}건을 확정했어요.`,
    skippedCount > 0 && `${skippedCount}건은 처리할 수 없어 제외했어요.`,
  ]
    .filter(Boolean)
    .join(' ');

function BookingList({ pendingCount }: { pendingCount: number }) {
  const router = useRouter();
  // 마지막 대기 건을 처리했을 때 보던 목록이 갑자기 전체로 바뀌지 않게, 연 때의 모습을 유지
  const [openedWithPending, setOpenedWithPending] = useState(pendingCount > 0);
  const spec = specOf(openedWithPending, useSearchParams().getAll('status').join());
  const list = useListParams(spec);
  const control = {
    ...list,
    // 일정은 프로그램 안에서 고르므로 프로그램 조건을 빼면 함께 뺌
    setFilters: (changes: Record<string, string>) =>
      list.setFilters(changes.programId === '' ? { ...changes, scheduleId: '' } : changes),
    resetFilters: () => {
      setOpenedWithPending(pendingCount > 0);
      list.resetFilters();
    },
  };
  const { filters } = control.params;
  const search = toBookingQuery(control.params);
  const query = useQuery({
    queryKey: [HOST_BOOKINGS_API, search],
    queryFn: () => apiFetch<PagedResult<Booking>>(`${HOST_BOOKINGS_API}?${search}`),
    placeholderData: keepPreviousData,
  });
  const { programOptions, scheduleOptions } = useProgramOptions(filters);
  const actions = useBookingActions(HOST_BOOKINGS_API);

  // 페이지나 조건을 바꾸면 보이지 않는 예약이 골라진 채 남지 않게, 고른 목록과 함께 기억
  const [chosen, setChosen] = useState<{ search: string; ids: number[] }>({ search, ids: [] });
  const selected =
    chosen.search === search && !query.isPlaceholderData
      ? (query.data?.items ?? []).filter(({ id, confirmable }) => confirmable && chosen.ids.includes(id)).map(({ id }) => id)
      : [];
  const { run, pending } = useProcess<'confirm'>({
    reload: [HOST_BOOKINGS_API, PENDING_BOOKINGS_API],
    statusLabels: STATUS_LABELS.booking,
  });
  const confirm = async () => {
    const json = { bookingIds: selected };
    const path = `${HOST_BOOKINGS_API}/confirmations`;
    if (await run<Schemas['BulkConfirmResult']>('confirm', path, confirmedMessage, { json })) {
      setChosen({ search, ids: [] });
    }
  };

  const status = { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.booking) };
  return (
    <>
      <Header>
        <Button
          variant="primary"
          disabled={selected.length === 0 || actions.pending !== null}
          loading={pending === 'confirm'}
          onClick={() => void confirm()}
        >
          {selected.length === 0 ? '선택한 예약 확정' : `선택한 ${selected.length}건 확정`}
        </Button>
      </Header>
      {pendingCount > 0 && <PendingNotice count={pendingCount} />}
      <PagedList
        caption="예약"
        control={control}
        query={query}
        panel={{
          table: (
            <ConditionTable>
              <ChipCondition control={control} {...status} />
              <ConditionRow label="프로그램">
                <ConditionSelect
                  control={control}
                  name="programId"
                  label="프로그램"
                  options={programOptions}
                  emptyLabel="전체 프로그램"
                  // 일정은 프로그램 안에서 고르므로 프로그램을 바꾸면 함께 뺌
                  clears={{ scheduleId: '' }}
                />
                <ConditionSelect
                  control={control}
                  name="scheduleId"
                  label="일정"
                  options={scheduleOptions}
                  emptyLabel={filters.programId ? '전체 일정' : '프로그램을 먼저 고르세요'}
                  disabled={!filters.programId}
                />
              </ConditionRow>
              <PeriodCondition control={control} />
              <SearchCondition control={control} name="q" label="검색어" placeholder="예약 번호, 이름, 연락처" />
            </ConditionTable>
          ),
          conditions: [
            ...chipConditions(control, status),
            ...chipConditions(control, { name: 'programId', label: '프로그램', options: programOptions }),
            ...chipConditions(control, { name: 'scheduleId', label: '일정', options: scheduleOptions }),
            ...periodConditions(control),
            ...(filters.q ? [{ label: `검색어: ${filters.q}`, onRemove: () => control.setFilters({ q: '' }) }] : []),
          ],
        }}
        rowKey={({ id }) => id}
        selection={{
          selected,
          onChange: (ids) => setChosen({ search, ids }),
          isSelectable: ({ confirmable }) => confirmable,
          rowLabel: ({ bookingNumber }) => bookingNumber,
        }}
        columns={[
          {
            key: 'number',
            header: '예약 번호',
            text: ({ bookingNumber }) => bookingNumber,
            href: ({ id }) => hostBookingPath(id),
          },
          { key: 'program', header: '프로그램', text: ({ programTitle }) => programTitle },
          { key: 'firstSession', header: '첫 회차', render: (booking) => scheduleLabel(booking) },
          { key: 'guest', header: '예약자', text: ({ guestName }) => guestLabel(guestName) },
          { key: 'phone', header: '연락처', render: ({ guestPhone }) => guestPhone && formatPhone(guestPhone) },
          { key: 'people', header: '인원', align: 'right', render: ({ people }) => `${people.toLocaleString('ko-KR')}명` },
          { key: 'status', header: '상태', render: ({ status }) => <BookingBadge status={status} /> },
          {
            key: 'todo',
            header: '확인할 일',
            render: ({ rejectDueAt, rejectDueSoon }) =>
              rejectDueAt && (
                <span className={rejectDueSoon ? 'font-bold text-warning' : ''}>
                  {`${formatAdminDateTime(rejectDueAt).slice(5)}까지${rejectDueSoon ? ' (기한 임박)' : ''}`}
                </span>
              ),
          },
          { key: 'requestedAt', header: '신청 시각', render: ({ requestedAt }) => formatAdminDateTime(requestedAt) },
          {
            key: 'actions',
            header: '더 보기',
            pinned: true,
            render: ({ id, bookingNumber, availableActions }) => (
              <RowMenu
                label={`${bookingNumber} 더 보기`}
                items={[
                  { label: '상세 보기', onSelect: () => router.push(hostBookingPath(id)) },
                  ...availableActions.map((action) => ({
                    label: BOOKING_ACTIONS[action].label,
                    disabled: actions.pending !== null || pending !== null,
                    onSelect: () => actions.start(id, action),
                  })),
                ]}
              />
            ),
          },
        ]}
        empty={
          <EmptyState
            message={
              !openedWithPending && isInitialFilters(control.params, spec)
                ? '아직 받은 예약이 없어요.'
                : '조건에 맞는 예약이 없어요.'
            }
          />
        }
      />
      {actions.reasonDialog}
    </>
  );
}

function PendingNotice({ count }: { count: number }) {
  return (
    <div
      role="status"
      className="mb-5 flex items-center gap-3 rounded-admin-card bg-badge-yellow px-4 py-3 text-badge-yellow-text"
    >
      <TriangleAlert aria-hidden className="size-5 shrink-0" />
      <p>
        <strong>{`처리 대기 ${count.toLocaleString('ko-KR')}건`}</strong>
        {/* 008 FR-005 */}
        <span className="ml-2">신청 뒤 48시간이나 첫 회차 시작까지 확정하지 않으면 자동으로 거절돼요.</span>
      </p>
    </div>
  );
}

/** 프로그램과 일정 조건의 항목 */
function useProgramOptions({ programId = '', scheduleId }: ListParams['filters']) {
  const programs = useQuery({
    queryKey: [OPTIONS_API],
    queryFn: () => apiFetch<Schemas['BookingFilterOptions']>(OPTIONS_API),
  });
  const schedules = useQuery({
    queryKey: [OPTIONS_API, programId],
    queryFn: () =>
      apiFetch<Schemas['BookingFilterOptions']>(`${OPTIONS_API}?programId=${encodeURIComponent(programId)}`),
    enabled: programId !== '',
  });
  return {
    programOptions:
      programs.data?.programs.map(({ id, title, deleted }) => ({
        value: String(id),
        label: deleted ? `${title} (${STATUS_LABELS.deletedProgram.DELETED})` : title,
      })) ?? unread(programId, '고른 프로그램'),
    scheduleOptions:
      programId === ''
        ? []
        : (schedules.data?.schedules.map((schedule) => ({
            value: String(schedule.id),
            label: scheduleLabel(schedule) + (schedule.cancelled ? ` (${STATUS_LABELS.schedule.CANCELLED})` : ''),
          })) ?? unread(scheduleId, '고른 일정')),
  };
}

/** 이름을 읽기 전에도 적용 중인 조건이 풀리지 않게 두는 항목 */
const unread = (value: string | undefined, label: string) => (value ? [{ value, label }] : []);
