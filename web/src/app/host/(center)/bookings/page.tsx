'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatPhone, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { TriangleAlert } from 'lucide-react';
import { useSearchParams } from 'next/navigation';
import { Suspense, useState } from 'react';

import { BookingBadge } from '@/components/booking/BookingBadge';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { Skeleton } from '@/components/list/Skeleton';
import { TruncatedText } from '@/components/list/TruncatedText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { guestLabel, HOST_BOOKINGS_API, hostBookingPath, PENDING_BOOKINGS_API } from '@/lib/host/bookings';
import { ALL, isInitialFilters, toApiQuery, type ListParams, type ListSpec, type SortOption } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type Schemas = components['schemas'];
type Booking = Schemas['HostBookingItem'];

const OPTIONS_API = `${HOST_BOOKINGS_API}/filter-options`;
const DATE_BASIS_LABELS = { FIRST_SESSION: '첫 회차 일시', REQUESTED: '신청 시각' };
const BY_FIRST_SESSION: SortOption = { value: 'firstSessionStartAt,asc', label: '첫 회차 가까운 순' };
const BY_REQUESTED_AT: SortOption = { value: 'requestedAt,desc', label: '신청 시각 최신순' };

/** 상태 조건마다 처음 정렬이 다르다 (008 contracts/booking-api.md 2장) */
const specOf = (openedWithPending: boolean, statusInAddress: string | null): ListSpec => {
  const status = openedWithPending ? 'REQUESTED' : ALL;
  return {
    filters: ['programId', 'scheduleId', 'status', 'dateBasis', 'from', 'to', 'q'],
    sorts:
      (statusInAddress || status) === 'REQUESTED'
        ? [BY_FIRST_SESSION, BY_REQUESTED_AT]
        : [BY_REQUESTED_AT, BY_FIRST_SESSION],
    defaults: { status, dateBasis: 'FIRST_SESSION' },
  };
};

function toBookingQuery(params: ListParams): string {
  const { status, dateBasis, ...filters } = params.filters;
  return toApiQuery({
    ...params,
    filters: {
      ...filters,
      ...(status !== ALL && { status }),
      // 기간 없이 기준만 고른 것은 조건이 아님
      ...((filters.from || filters.to) && { dateBasis }),
    },
  });
}

/** H-07 예약 목록 (008 FR-004, 009 FR-003) */
export default function Page() {
  return (
    <Suspense>
      <Bookings />
    </Suspense>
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
  <PageHeader title="예약" crumb="호스트 센터" actions={children} />
);

const scheduleLabel = ({ firstSessionStartAt, sessionCount }: Pick<Booking, 'firstSessionStartAt' | 'sessionCount'>) =>
  formatAdminDateTime(firstSessionStartAt) + (sessionCount > 1 ? ` 외 ${sessionCount - 1}회` : '');

const confirmedMessage = ({ confirmedCount, skippedCount }: Schemas['BulkConfirmResult']) =>
  [
    confirmedCount > 0 && `${confirmedCount}건을 확정했어요.`,
    skippedCount > 0 && `${skippedCount}건은 처리할 수 없어 제외했어요.`,
  ]
    .filter(Boolean)
    .join(' ');

function BookingList({ pendingCount }: { pendingCount: number }) {
  // 마지막 대기 건을 처리했을 때 보던 목록이 갑자기 전체로 바뀌지 않게, 연 때의 모습을 유지
  const [openedWithPending, setOpenedWithPending] = useState(pendingCount > 0);
  const spec = specOf(openedWithPending, useSearchParams().get('status'));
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
  const { programOptions, scheduleOptions, onProgramChange } = useProgramOptions(filters);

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

  const basisLabel = DATE_BASIS_LABELS[filters.dateBasis as keyof typeof DATE_BASIS_LABELS] ?? '기간';
  return (
    <>
      <Header>
        <Button
          variant="primary"
          disabled={selected.length === 0}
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
        filters={[
          { name: 'programId', label: '프로그램', options: programOptions, onChange: onProgramChange },
          {
            name: 'scheduleId',
            label: '일정',
            options: scheduleOptions,
            emptyLabel: scheduleOptions.length === 0 ? '프로그램을 먼저 고르세요' : undefined,
          },
          { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.booking) },
          { name: 'dateBasis', label: '기간 기준', options: toOptions(DATE_BASIS_LABELS), alwaysChosen: true },
          { name: 'from', label: '시작일', type: 'date', conditionLabel: `${basisLabel} 시작일` },
          { name: 'to', label: '종료일', type: 'date', conditionLabel: `${basisLabel} 종료일` },
          { name: 'q', label: '검색', placeholder: '예약 번호, 이름, 연락처' },
        ]}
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
          {
            key: 'program',
            header: '프로그램 / 첫 회차 일시',
            render: (booking) => (
              <span className="flex flex-col py-1.5">
                <TruncatedText text={booking.programTitle} />
                <span className="text-admin-caption text-text-muted">{scheduleLabel(booking)}</span>
              </span>
            ),
          },
          { key: 'guest', header: '예약자', text: ({ guestName }) => guestLabel(guestName) },
          { key: 'phone', header: '연락처', render: ({ guestPhone }) => guestPhone && formatPhone(guestPhone) },
          { key: 'people', header: '인원', align: 'right', render: ({ people }) => `${people.toLocaleString('ko-KR')}명` },
          {
            key: 'status',
            header: '상태',
            render: ({ status, rejectDueSoon }) => (
              <span className="flex items-center gap-2">
                <BookingBadge status={status} />
                {rejectDueSoon && <span className="text-admin-caption font-bold text-warning">기한 임박</span>}
              </span>
            ),
          },
          { key: 'requestedAt', header: '신청 시각', render: ({ requestedAt }) => formatAdminDateTime(requestedAt) },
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

/** 프로그램과 일정 조건의 항목. 일정은 "검색"을 누르기 전이라도 고른 프로그램의 것을 보인다 */
function useProgramOptions(filters: ListParams['filters']) {
  const applied = JSON.stringify(filters);
  const [draft, setDraft] = useState<{ applied: string; programId: string } | null>(null);
  // 조건을 적용하거나 해제하면 조건 칸도 주소의 값으로 돌아감
  const chosenProgramId = draft?.applied === applied ? draft.programId : (filters.programId ?? '');

  const programs = useQuery({
    queryKey: [OPTIONS_API],
    queryFn: () => apiFetch<Schemas['BookingFilterOptions']>(OPTIONS_API),
  });
  const schedules = useQuery({
    queryKey: [OPTIONS_API, chosenProgramId],
    queryFn: () =>
      apiFetch<Schemas['BookingFilterOptions']>(`${OPTIONS_API}?programId=${encodeURIComponent(chosenProgramId)}`),
    enabled: chosenProgramId !== '',
  });
  return {
    programOptions:
      programs.data?.programs.map(({ id, title, deleted }) => ({
        value: String(id),
        label: deleted ? `${title} (${STATUS_LABELS.deletedProgram.DELETED})` : title,
      })) ?? unread(filters.programId, '고른 프로그램'),
    scheduleOptions:
      chosenProgramId === ''
        ? []
        : (schedules.data?.schedules.map((schedule) => ({
            value: String(schedule.id),
            label: scheduleLabel(schedule) + (schedule.cancelled ? ` (${STATUS_LABELS.schedule.CANCELLED})` : ''),
          })) ?? unread(chosenProgramId === filters.programId ? filters.scheduleId : undefined, '고른 일정')),
    onProgramChange: (value: string) => setDraft({ applied, programId: value }),
  };
}

/** 이름을 읽기 전에도 적용 중인 조건이 풀리지 않게 두는 항목 */
const unread = (value: string | undefined, label: string) => (value ? [{ value, label }] : []);
