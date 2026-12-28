'use client';

import type { components } from '@gachibook/api-types';
import {
  BOOKING_POLICY,
  formatDateTime,
  formatPhone,
  formatPrice,
  formatSessions,
  STATUS_LABELS,
} from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { useState } from 'react';

import { BookingBadge, DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { BookingReason } from '@/components/booking/BookingReason';
import { Photo } from '@/components/display/Photo';
import { LeaveScope } from '@/components/form/LeaveScope';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { PlaceMap } from '@/components/program/PlaceMap';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { BOOKINGS_API, BOOKINGS_PATH } from '@/lib/booking/bookings';

import { CancelDialog, type CancelReason } from './CancelDialog';
import { ReducePeopleDialog } from './ReducePeopleDialog';

type Booking = components['schemas']['MyBookingDetail'];

export function BookingDetail({ id }: { id: string }) {
  const api = `${BOOKINGS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Booking>(api) });
  return (
    <LeaveScope>
      <ScreenHeader title="예약 상세" parent={{ href: BOOKINGS_PATH, label: '내 예약' }} />
      <QueryView query={query}>{(booking) => <Content booking={booking} api={api} />}</QueryView>
    </LeaveScope>
  );
}

function Content({ booking, api }: { booking: Booking; api: string }) {
  const { announcements, availableActions, detailAddress, guestCancelDueAt, host, program, reason, roadAddress } = booking;
  const [opened, setOpened] = useState<'cancel' | 'reduce' | null>(null);
  const { run, pending } = useProcess<'cancel' | 'reduce'>({
    reload: [api],
    statusLabels: STATUS_LABELS.guestBooking,
    staleCodes: ['BOOKING_DEADLINE_PASSED', 'CONFLICT_MODIFIED'],
  });

  // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
  const cancel = async (json: CancelReason) => {
    await run('cancel', `${api}/cancellation`, '예약을 취소했어요.', { json });
    setOpened(null);
  };
  const reduce = async (people: number) => {
    const json = { people, version: booking.version };
    await run('reduce', `${api}/people`, `인원을 ${people}명으로 줄였어요.`, { method: 'PUT', json });
    setOpened(null);
  };

  return (
    <div className="flex flex-col gap-8 lg:grid lg:grid-cols-[minmax(0,1fr)_360px] lg:items-start lg:gap-x-10">
      <div className="flex min-w-0 flex-col gap-8">
        <div className="flex flex-col gap-4">
          <div className="flex flex-wrap items-center gap-2">
            <BookingBadge status={booking.status} />
            {program.deleted && <DeletedProgramBadge />}
            <span className="text-caption text-text-muted tabular-nums">예약 번호 {booking.bookingNumber}</span>
          </div>
          <div className="relative flex items-center gap-3">
            <Photo src={program.coverImageUrl} alt="대표 사진" className="size-16 shrink-0 rounded-control" />
            <h2 className="min-w-0 text-subtitle break-words">
              {program.deleted ? (
                program.title
              ) : (
                // 사진을 눌러도 열리게 링크를 줄 전체로 넓힘
                <Link href={`/programs/${program.id}`} className="after:absolute after:inset-0">
                  {program.title}
                </Link>
              )}
            </h2>
          </div>
        </div>

        <dl className="grid grid-cols-[96px_minmax(0,1fr)] gap-x-3 gap-y-2.5 [&_dt]:text-text-muted">
          {reason && (
            <>
              <dt>사유</dt>
              <dd className="flex flex-col gap-1">
                <BookingReason reason={reason} />
              </dd>
            </>
          )}
          <dt>일시</dt>
          <dd>{formatSessions(booking.sessionStartAts)}</dd>
          <dt>인원</dt>
          <dd>{booking.people}명</dd>
          <dt>1인당 가격</dt>
          <dd className="tabular-nums">{formatPrice(booking.unitPrice)}</dd>
          <dt>예상 금액</dt>
          <dd className="font-bold tabular-nums">{formatPrice(booking.estimatedAmount)}</dd>
          <dt>신청 시각</dt>
          <dd>{formatDateTime(booking.requestedAt)}</dd>
        </dl>

        {announcements.length > 0 && (
          <Section title="호스트 안내">
            <ul className="flex flex-col gap-4">
              {announcements.map(({ id, content, sentAt }) => (
                <li key={id} className="flex flex-col gap-1">
                  <p className="text-caption text-text-muted">{formatDateTime(sentAt)}</p>
                  <p className="break-words whitespace-pre-line">{content}</p>
                </li>
              ))}
            </ul>
          </Section>
        )}
        {host && (
          <Section title="호스트">
            <p className="font-bold break-words">{host.activityName}</p>
            <a href={`tel:${host.phone}`} className="self-start text-primary tabular-nums">
              {formatPhone(host.phone)}
            </a>
          </Section>
        )}
        {roadAddress && (
          <Section title="장소">
            <PlaceMap roadAddress={roadAddress} detailAddress={detailAddress} />
          </Section>
        )}
        {program.materials && (
          <Section title="준비물">
            <p className="break-words whitespace-pre-line">{program.materials}</p>
          </Section>
        )}
      </div>

      <Actions
        booking={booking}
        onCancel={() => setOpened('cancel')}
        onReduce={() => setOpened('reduce')}
      />
      {availableActions.includes('CANCEL') && (
        <CancelDialog
          open={opened === 'cancel'}
          pending={pending !== null}
          onConfirm={(json) => void cancel(json)}
          onClose={() => setOpened(null)}
        />
      )}
      {availableActions.includes('REDUCE_PEOPLE') && guestCancelDueAt && (
        <ReducePeopleDialog
          // 인원이 바뀌면 고르던 값을 새 인원에 맞춤
          key={booking.version}
          open={opened === 'reduce'}
          people={booking.people}
          unitPrice={booking.unitPrice}
          pending={pending !== null}
          onConfirm={(people) => void reduce(people)}
          onClose={() => setOpened(null)}
        />
      )}
    </div>
  );
}

type ActionsProps = { booking: Booking; onCancel: () => void; onReduce: () => void };

/** 지금 할 수 있는 동작과 기한. 할 수 없으면 이유를 알린다 (008 contracts/screens.md 2장) */
function Actions({ booking, onCancel, onReduce }: ActionsProps) {
  const { availableActions, guestCancelDueAt, rejectDueAt, status } = booking;
  if (status !== 'REQUESTED' && status !== 'CONFIRMED') {
    return null;
  }
  const canCancel = availableActions.includes('CANCEL');
  return (
    <div className="flex flex-col gap-4 lg:rounded-card lg:border lg:border-divider lg:bg-card lg:p-6 lg:shadow-card">
      {!canCancel && (
        <Notice>
          {status === 'REQUESTED'
            ? '처리 기한이 지나 곧 거절로 바뀌어요.'
            : '취소할 수 있는 기한이 지났어요. 바꿀 일이 있으면 호스트에게 연락해 주세요.'}
        </Notice>
      )}
      {canCancel && (
        <>
          {status === 'REQUESTED' && rejectDueAt && (
            <p>{formatDateTime(rejectDueAt)}까지 확정되지 않으면 자동으로 거절돼요.</p>
          )}
          {guestCancelDueAt && (
            <p className="text-text-muted">{formatDateTime(guestCancelDueAt)}까지 취소할 수 있어요.</p>
          )}
          <p className="text-text-muted">{BOOKING_POLICY.addPeople}</p>
          <div className="flex gap-2 *:flex-1">
            {availableActions.includes('REDUCE_PEOPLE') && <Button onClick={onReduce}>인원 줄이기</Button>}
            <Button onClick={onCancel}>예약 취소</Button>
          </div>
        </>
      )}
    </div>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-2">
      <h2 className="text-title">{title}</h2>
      {children}
    </section>
  );
}
