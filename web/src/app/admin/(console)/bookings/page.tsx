'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { AccessNotice } from '@/components/admin/AccessNotice';
import { ExportButtons } from '@/components/admin/ExportButtons';
import { BookedProgramTitle, BookingBadge } from '@/components/booking/BookingBadge';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { ADMIN_BOOKINGS_API, adminBookingPath } from '@/lib/admin/operations';
import { apiFetch } from '@/lib/api/client';
import { DATE_BASIS_LABELS, guestLabel, scheduleLabel } from '@/lib/host/bookings';
import { toApiQuery, type ListParams, type ListSpec } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type Booking = components['schemas']['AdminBookingItem'];

const SPEC: ListSpec = {
  filters: [
    'activityName',
    'programTitle',
    'status',
    'dateBasis',
    'from',
    'to',
    'bookingNumber',
    'guestName',
    'guestPhone',
  ],
  sorts: [
    { value: 'requestedAt,desc', label: '신청 최신순' },
    { value: 'firstSessionStartAt,asc', label: '첫 회차 가까운 순' },
  ],
  defaults: { dateBasis: 'FIRST_SESSION' },
};

/** 기간 없이 기준만 고른 것은 조건이 아니다 */
function appliedConditions({ dateBasis, ...filters }: ListParams['filters']): ListParams['filters'] {
  return filters.from || filters.to ? { ...filters, dateBasis } : filters;
}

/** A-12 예약 목록 (011 FR-001, FR-004, FR-005) */
export default function Page() {
  return (
    <Suspense>
      <Bookings />
    </Suspense>
  );
}

function Bookings() {
  const control = useListParams(SPEC);
  const { filters } = control.params;
  const conditions = appliedConditions(filters);
  const search = toApiQuery({ ...control.params, filters: conditions });
  const query = useQuery({
    queryKey: [ADMIN_BOOKINGS_API, search],
    queryFn: () => apiFetch<PagedResult<Booking>>(`${ADMIN_BOOKINGS_API}?${search}`),
    placeholderData: keepPreviousData,
  });
  const basisLabel = DATE_BASIS_LABELS[filters.dateBasis as keyof typeof DATE_BASIS_LABELS] ?? '기간';
  return (
    <>
      <PageHeader
        title="예약"
        crumb="백오피스"
        actions={<ExportButtons api={ADMIN_BOOKINGS_API} conditions={conditions} count={query.data?.totalElements} />}
      />
      <AccessNotice kind="list" />
      <PagedList
        caption="예약"
        control={control}
        query={query}
        filters={[
          { name: 'activityName', label: '호스트', placeholder: '활동명' },
          { name: 'programTitle', label: '프로그램', placeholder: '제목' },
          { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.booking) },
          { name: 'dateBasis', label: '기간 기준', options: toOptions(DATE_BASIS_LABELS), alwaysChosen: true },
          { name: 'from', label: '시작일', type: 'date', conditionLabel: `${basisLabel} 시작일` },
          { name: 'to', label: '종료일', type: 'date', conditionLabel: `${basisLabel} 종료일` },
          { name: 'bookingNumber', label: '예약 번호', placeholder: '검색어' },
          { name: 'guestName', label: '예약자 이름', placeholder: '검색어' },
          { name: 'guestPhone', label: '예약자 연락처', placeholder: '검색어' },
        ]}
        rowKey={({ id }) => id}
        columns={[
          {
            key: 'number',
            header: '예약 번호',
            text: ({ bookingNumber }) => bookingNumber,
            href: ({ id }) => adminBookingPath(id),
          },
          {
            key: 'program',
            header: '프로그램',
            render: ({ programTitle, programDeleted }) => <BookedProgramTitle title={programTitle} deleted={programDeleted} />,
          },
          { key: 'host', header: '호스트', text: ({ hostActivityName }) => guestLabel(hostActivityName) },
          { key: 'schedule', header: '첫 회차 일시', render: scheduleLabel },
          { key: 'guest', header: '예약자', text: ({ guestName }) => guestLabel(guestName) },
          // 011 FR-004: 서버가 가려서 주는 값 그대로
          { key: 'phone', header: '연락처', render: ({ maskedGuestPhone }) => maskedGuestPhone ?? '-' },
          { key: 'people', header: '인원', align: 'right', render: ({ people }) => `${people.toLocaleString('ko-KR')}명` },
          { key: 'status', header: '상태', render: ({ status }) => <BookingBadge status={status} /> },
          { key: 'requestedAt', header: '신청 시각', render: ({ requestedAt }) => formatAdminDateTime(requestedAt) },
        ]}
        empty={
          <EmptyState
            message={
              Object.keys(conditions).length > 0 ? '조건에 맞는 예약이 없습니다.' : '들어온 예약이 없습니다.'
            }
          />
        }
      />
    </>
  );
}
