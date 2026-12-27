'use client';

import type { components } from '@gachibook/api-types';
import { formatDateTime, formatSessions } from '@gachibook/shared';
import { CircleCheck } from 'lucide-react';
import { useEffect, useRef } from 'react';

import { BookingBadge } from '@/components/booking/BookingBadge';
import { ButtonLink } from '@/components/ui/Button';
import { bookingPath } from '@/lib/booking/bookings';

import { PushInvitation } from './PushInvitation';

/** 신청 결과. 신청됨이면 자동 거절 기한을 함께 알린다 (008 C-04) */
export function BookingResult({ booking }: { booking: components['schemas']['MyBookingDetail'] }) {
  const { bookingNumber, id, people, program, rejectDueAt, sessionStartAts, status } = booking;
  const heading = useRef<HTMLHeadingElement>(null);
  // 양식이 사라진 자리에서 결과부터 보고 듣게 함
  useEffect(() => {
    window.scrollTo(0, 0);
    heading.current?.focus({ preventScroll: true });
  }, []);
  return (
    <div className="mx-auto flex max-w-[440px] flex-col items-stretch gap-6 pt-10 text-center">
      <CircleCheck aria-hidden className="mx-auto size-16 text-success" />
      <div className="flex flex-col gap-2">
        <h2 ref={heading} tabIndex={-1} className="text-display outline-none">
          {status === 'CONFIRMED' ? '예약이 확정됐어요' : '예약을 신청했어요'}
        </h2>
        {status === 'REQUESTED' && rejectDueAt && (
          <p className="text-text-muted">
            {formatDateTime(rejectDueAt)}까지 확정되지 않으면 자동으로 거절돼요.
          </p>
        )}
      </div>
      <div className="flex flex-col gap-2 rounded-card border border-divider bg-card p-4 text-left">
        <div className="flex flex-wrap items-center gap-2">
          <BookingBadge status={status} />
          <span className="text-caption text-text-muted tabular-nums">{bookingNumber}</span>
        </div>
        <p className="text-subtitle break-words">{program.title}</p>
        <p className="text-text-muted">{`${formatSessions(sessionStartAts)} · ${people}명`}</p>
      </div>
      {status === 'REQUESTED' && <PushInvitation />}
      <div className="flex flex-col gap-2 md:flex-row-reverse md:justify-center">
        <ButtonLink href={bookingPath(id)} variant="primary">
          예약 보기
        </ButtonLink>
        <ButtonLink href="/programs">다른 프로그램 둘러보기</ButtonLink>
      </div>
    </div>
  );
}
