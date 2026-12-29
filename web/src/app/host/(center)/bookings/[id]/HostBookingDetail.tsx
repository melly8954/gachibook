'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatPhone, formatPrice, STATUS_LABELS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { Copy } from 'lucide-react';
import Link from 'next/link';

import { Facts, LongText } from '@/components/admin/Panel';
import { DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { BookingReason } from '@/components/booking/BookingReason';
import { BOOKING_TONES } from '@/components/display/bookingStatusTone';
import { TONES } from '@/components/display/StatusBadge';
import { LeaveScope } from '@/components/form/LeaveScope';
import { BOOKING_ACTIONS, useBookingActions, type BookingAction } from '@/components/host/useBookingActions';
import { PageHeader } from '@/components/layout/PageHeader';
import { SplitSection, SplitSections } from '@/components/layout/SplitSections';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { guestLabel, HOST_BOOKINGS_API, HOST_BOOKINGS_PATH } from '@/lib/host/bookings';
import { programPath } from '@/lib/host/programs';
import { useCopy } from '@/lib/share/useCopy';

type Booking = components['schemas']['HostBookingDetail'];

/** H-08 예약 상세. 확정, 거절, 취소, 노쇼 표시와 철회를 한다 */
export function HostBookingDetail({ id }: { id: string }) {
  const api = `${HOST_BOOKINGS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Booking>(api) });
  return (
    <LeaveScope>
      <QueryView query={query}>{(booking) => <Content api={api} booking={booking} />}</QueryView>
    </LeaveScope>
  );
}

/** 상태 상자에 두는 차례. 주 버튼인 확정이 맨 오른쪽이다 */
const ACTION_ORDER: BookingAction[] = ['CANCEL', 'REJECT', 'CONFIRM', 'MARK_NO_SHOW', 'WITHDRAW_NO_SHOW'];

function Content({ api, booking }: { api: string; booking: Booking }) {
  const { availableActions, guestPhone, initialPeople, people, program, reason, sessionStartAts, status } = booking;
  const { pending, start, reasonDialog } = useBookingActions(api);

  return (
    <>
      <PageHeader
        title={`예약 ${booking.bookingNumber}`}
        back={{ href: HOST_BOOKINGS_PATH, label: '예약 관리' }}
      />
      <section
        aria-label="예약 상태"
        className={`mb-5 flex flex-wrap items-center justify-between gap-4 rounded-admin-card px-6 py-4 ${TONES[BOOKING_TONES[status]]}`}
      >
        <div>
          <p className="text-admin-title">{STATUS_LABELS.booking[status]}</p>
          <Due booking={booking} />
        </div>
        <div className="flex gap-2 empty:hidden">
          {ACTION_ORDER.filter((action) => availableActions.includes(action)).map((action) => (
            <Button
              key={action}
              variant={action === 'CONFIRM' ? 'primary' : 'secondary'}
              disabled={pending !== null}
              loading={pending === action}
              onClick={() => start(booking.id, action)}
            >
              {BOOKING_ACTIONS[action].label}
            </Button>
          ))}
        </div>
      </section>
      <SplitSections>
        <SplitSection title="예약 내용" description="손님이 신청한 내용이에요.">
          <Facts
            items={[
              ...(reason
                ? [
                    [
                      '사유',
                      <span key="reason" className="flex flex-col">
                        <BookingReason reason={reason} />
                      </span>,
                    ] as [string, React.ReactNode],
                  ]
                : []),
              [
                '프로그램',
                program.deleted ? (
                  <span key="program" className="flex flex-wrap items-center gap-2">
                    <LongText>{program.title}</LongText>
                    <DeletedProgramBadge />
                  </span>
                ) : (
                  <Link key="program" href={programPath(program.id)} className="wrap-anywhere text-primary">
                    {program.title}
                  </Link>
                ),
              ],
              [
                '회차 일시',
                <ol key="sessions" className="flex flex-col tabular-nums">
                  {sessionStartAts.map((startAt) => (
                    <li key={startAt}>{formatAdminDateTime(startAt)}</li>
                  ))}
                </ol>,
              ],
              ['인원', people < initialPeople ? `${people}명 (처음 ${initialPeople}명)` : `${people}명`],
              ['1인당 가격', formatPrice(booking.unitPrice)],
              [
                '예상 금액',
                <span key="amount">
                  <span className="font-bold">{formatPrice(booking.estimatedAmount)}</span>
                  {booking.estimatedAmount > 0 && ' (현장 결제)'}
                </span>,
              ],
            ]}
          />
        </SplitSection>
        <SplitSection title="예약자" description="이름과 연락처만 볼 수 있어요.">
          <Facts
            items={[
              ['이름', <LongText key="name">{guestLabel(booking.guestName)}</LongText>],
              ...(guestPhone
                ? [['연락처', <Phone key="phone" number={formatPhone(guestPhone)} />] as [string, React.ReactNode]]
                : []),
            ]}
          />
        </SplitSection>
        <SplitSection title="기록" description="신청하고 마지막으로 바뀐 때예요.">
          <Facts
            items={[
              ['신청 시각', formatAdminDateTime(booking.requestedAt)],
              ['변경 시각', formatAdminDateTime(booking.lastChangedAt)],
            ]}
          />
        </SplitSection>
      </SplitSections>
      {reasonDialog}
    </>
  );
}

function Phone({ number }: { number: string }) {
  const copy = useCopy();
  return (
    <span className="flex items-center gap-2 tabular-nums">
      {number}
      <button
        type="button"
        aria-label="연락처 복사"
        onClick={() => void copy(number, '연락처를 복사했어요.', '연락처를 복사하지 못했어요. 직접 선택해 복사해 주세요.')}
        className="-my-1 rounded-admin-control p-1.5 text-text-muted hover:bg-surface"
      >
        <Copy aria-hidden className="size-4" />
      </button>
    </span>
  );
}

/** 지금 할 수 있는 처리의 기한 (008 H-08) */
function Due({ booking }: { booking: Booking }) {
  const { availableActions, hostCancelDueAt, noShowDueAt, noShowWithdrawDueAt, rejectDueAt, status } = booking;
  const can = (action: BookingAction) => availableActions.includes(action);
  if (status === 'REQUESTED') {
    // 자동 거절은 10분마다 돌아 기한이 지난 뒤에도 잠시 신청됨으로 남음 (008 FR-005)
    return can('REJECT') && rejectDueAt ? (
      <p>
        {`${formatAdminDateTime(rejectDueAt)}까지 처리하지 않으면 자동으로 거절돼요.`}
      </p>
    ) : (
      <p>처리 기한이 지나 곧 거절로 바뀌어요.</p>
    );
  }
  const dues: [BookingAction, string | null, string][] = [
    ['CANCEL', hostCancelDueAt, '취소할'],
    ['MARK_NO_SHOW', noShowDueAt, '노쇼로 표시할'],
    ['WITHDRAW_NO_SHOW', noShowWithdrawDueAt, '철회할'],
  ];
  const due = dues.find(([action]) => can(action));
  return due?.[1] ? (
    <p>{`${formatAdminDateTime(due[1])}까지 ${due[2]} 수 있어요.`}</p>
  ) : null;
}
