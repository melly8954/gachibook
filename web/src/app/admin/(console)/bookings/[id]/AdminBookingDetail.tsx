'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatPhone, formatPrice, STATUS_LABELS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';

import { AccessNotice } from '@/components/admin/AccessNotice';
import { Facts, LongText, Panel } from '@/components/admin/Panel';
import { BookingBadge, DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { BookingReason } from '@/components/booking/BookingReason';
import { PageHeader } from '@/components/layout/PageHeader';
import { DataTable } from '@/components/list/DataTable';
import { QueryView } from '@/components/list/QueryView';
import {
  ADMIN_BOOKINGS_API,
  ADMIN_BOOKINGS_PATH,
  adminHostPath,
  adminMemberPath,
  adminProgramPath,
} from '@/lib/admin/operations';
import { apiFetch } from '@/lib/api/client';
import { guestLabel } from '@/lib/host/bookings';

type Schemas = components['schemas'];
type Booking = Schemas['AdminBookingDetail'];

const people = (count: number) => `${count.toLocaleString('ko-KR')}명`;

export function AdminBookingDetail({ id }: { id: string }) {
  const api = `${ADMIN_BOOKINGS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Booking>(api) });
  return (
    <QueryView query={query}>
      {(booking) => (
        <>
          <PageHeader
            title={`예약 ${booking.bookingNumber}`}
            crumb="백오피스"
            back={{ href: ADMIN_BOOKINGS_PATH, label: '예약' }}
          />
          <AccessNotice kind="detail" />
          <div className="flex flex-col gap-5">
            <div className="grid grid-cols-2 items-start gap-5">
              <Panel title="예약">
                <Facts items={bookingFacts(booking)} />
              </Panel>
              <Guest guest={booking.guest} />
            </div>
            <Histories items={booking.histories} />
          </div>
        </>
      )}
    </QueryView>
  );
}

const DetailLink = ({ href, children }: { href: string; children: string }) => (
  <Link href={href} className="wrap-anywhere text-primary">
    {children}
  </Link>
);

const Reason = ({ reason }: { reason: Schemas['BookingReasonView'] }) => (
  <span className="flex flex-col">
    <BookingReason reason={reason} />
  </span>
);

function bookingFacts(booking: Booking): [string, React.ReactNode][] {
  const { estimatedAmount, host, initialPeople, program, reason, rejectDueAt } = booking;
  return [
    ['예약 번호', booking.bookingNumber],
    ['상태', <BookingBadge key="status" status={booking.status} />],
    ...(reason ? [['사유', <Reason key="reason" reason={reason} />] as [string, React.ReactNode]] : []),
    ...(rejectDueAt ? [['자동 거절 기한', formatAdminDateTime(rejectDueAt)] as [string, string]] : []),
    [
      '프로그램',
      <span key="program" className="flex flex-wrap items-center gap-2">
        <DetailLink href={adminProgramPath(program.id)}>{program.title}</DetailLink>
        {program.deleted && <DeletedProgramBadge />}
      </span>,
    ],
    [
      '호스트',
      host ? (
        <DetailLink key="host" href={adminHostPath(host.memberId)}>
          {host.activityName}
        </DetailLink>
      ) : (
        guestLabel(null)
      ),
    ],
    [
      '회차 일시',
      <ol key="sessions" className="flex flex-col tabular-nums">
        {booking.sessionStartAts.map((startAt) => (
          <li key={startAt}>{formatAdminDateTime(startAt)}</li>
        ))}
      </ol>,
    ],
    ['인원', people(booking.people) + (booking.people < initialPeople ? ` (처음 ${people(initialPeople)})` : '')],
    ['신청 당시 1인당 가격', formatPrice(booking.unitPrice)],
    ['예상 금액', formatPrice(estimatedAmount) + (estimatedAmount > 0 ? ' (현장 결제)' : '')],
    ['신청 시각', formatAdminDateTime(booking.requestedAt)],
    ['변경 시각', formatAdminDateTime(booking.lastChangedAt)],
  ];
}

function Guest({ guest }: { guest: Booking['guest'] }) {
  return (
    <Panel title="예약자">
      {guest ? (
        <Facts
          items={[
            [
              '이름',
              <DetailLink key="name" href={adminMemberPath(guest.memberId)}>
                {guest.name}
              </DetailLink>,
            ],
            ['이메일', <LongText key="email">{guest.email}</LongText>],
            ['연락처', formatPhone(guest.phone)],
          ]}
        />
      ) : (
        <p>{guestLabel(null)}</p>
      )}
    </Panel>
  );
}

/** 바뀐 순서대로의 이력. 인원만 바뀐 줄은 상태 대신 인원을 보인다 (008 FR-007) */
function Histories({ items }: { items: Schemas['AdminBookingHistory'][] }) {
  return (
    <Panel title="상태 이력">
      <DataTable
        caption="상태 이력"
        rows={items}
        rowKey={({ createdAt, kind, status }) => `${createdAt}-${kind}-${status}`}
        columns={[
          { key: 'createdAt', header: '시각', render: ({ createdAt }) => formatAdminDateTime(createdAt) },
          { key: 'actor', header: '주체', render: ({ actor }) => STATUS_LABELS.bookingActor[actor] },
          {
            key: 'change',
            header: '바뀐 상태',
            render: ({ kind, status, people: count }) =>
              kind === 'STATUS' ? <BookingBadge status={status} /> : `인원 ${people(count)}으로 변경`,
          },
          {
            key: 'reason',
            header: '사유',
            render: ({ reason }) =>
              reason ? (
                // 상세의 이력이라 줄이지 않고 여러 줄로 모두 보임
                <span className="block min-w-60 py-2.5 whitespace-normal">
                  <Reason reason={reason} />
                </span>
              ) : (
                '-'
              ),
          },
        ]}
      />
    </Panel>
  );
}
