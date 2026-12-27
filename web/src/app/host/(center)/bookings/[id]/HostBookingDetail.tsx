'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatPhone, formatPrice, STATUS_LABELS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { useState } from 'react';

import { Facts, LongText, Panel } from '@/components/admin/Panel';
import { BookingBadge, DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { BookingReason } from '@/components/booking/BookingReason';
import { ReasonDialog } from '@/components/feedback/ReasonDialog';
import { LeaveScope } from '@/components/form/LeaveScope';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { guestLabel, HOST_BOOKINGS_API, HOST_BOOKINGS_PATH, PENDING_BOOKINGS_API } from '@/lib/host/bookings';
import { programPath } from '@/lib/host/programs';

type Booking = components['schemas']['HostBookingDetail'];
type Action = Booking['availableActions'][number];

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

function Content({ api, booking }: { api: string; booking: Booking }) {
  const { availableActions, guestPhone, initialPeople, people, program, reason, sessionStartAts, status } = booking;
  const [asking, setAsking] = useState<'REJECT' | 'CANCEL' | null>(null);
  const { run, pending } = useProcess<Action>({
    reload: [api, PENDING_BOOKINGS_API],
    statusLabels: STATUS_LABELS.booking,
    staleCodes: ['BOOKING_DEADLINE_PASSED'],
  });
  const can = (action: Action) => availableActions.includes(action);
  const process = async (action: Action, path: string, done: string, json?: { reason: string }) => {
    await run(action, `${api}${path}`, done, { json });
    // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
    setAsking(null);
  };
  const busy = pending !== null;

  return (
    <>
      <PageHeader
        title={`예약 ${booking.bookingNumber}`}
        crumb="예약 › 상세"
        back={{ href: HOST_BOOKINGS_PATH }}
        actions={
          <>
            {can('CANCEL') && (
              <Button disabled={busy} onClick={() => setAsking('CANCEL')}>
                호스트 취소
              </Button>
            )}
            {can('REJECT') && (
              <Button disabled={busy} onClick={() => setAsking('REJECT')}>
                거절
              </Button>
            )}
            {can('CONFIRM') && (
              <Button
                variant="primary"
                disabled={busy}
                loading={pending === 'CONFIRM'}
                onClick={() => void process('CONFIRM', '/confirmation', '예약을 확정했어요.')}
              >
                확정
              </Button>
            )}
            {can('MARK_NO_SHOW') && (
              <Button
                disabled={busy}
                loading={pending === 'MARK_NO_SHOW'}
                onClick={() => void process('MARK_NO_SHOW', '/no-show', '노쇼로 표시했어요.')}
              >
                노쇼로 표시
              </Button>
            )}
            {can('WITHDRAW_NO_SHOW') && (
              <Button
                disabled={busy}
                loading={pending === 'WITHDRAW_NO_SHOW'}
                onClick={() => void process('WITHDRAW_NO_SHOW', '/no-show-withdrawal', '노쇼 표시를 철회했어요.')}
              >
                노쇼 철회
              </Button>
            )}
          </>
        }
      />
      <div className="grid grid-cols-[minmax(0,2fr)_minmax(0,1fr)] items-start gap-5">
        <Panel title="예약">
          <Facts
            items={[
              [
                '상태',
                <span key="status" className="flex flex-wrap items-center gap-x-3 gap-y-1">
                  <BookingBadge status={status} />
                  <Due booking={booking} />
                </span>,
              ],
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
              ['신청 시각', formatAdminDateTime(booking.requestedAt)],
              ['변경 시각', formatAdminDateTime(booking.lastChangedAt)],
            ]}
          />
        </Panel>
        <Panel title="예약자">
          <Facts
            items={[
              ['이름', <LongText key="name">{guestLabel(booking.guestName)}</LongText>],
              ...(guestPhone ? [['연락처', formatPhone(guestPhone)] as [string, React.ReactNode]] : []),
            ]}
          />
          <p className="text-admin-caption text-text-muted">예약자의 이름과 연락처만 볼 수 있어요.</p>
        </Panel>
      </div>
      {can('REJECT') && (
        <ReasonDialog
          open={asking === 'REJECT'}
          title="예약을 거절할까요?"
          reasonLabel="거절 사유"
          confirmLabel="예약 거절"
          pending={pending === 'REJECT'}
          warnOnLeave
          onConfirm={(text) => void process('REJECT', '/rejection', '예약을 거절했어요.', { reason: text })}
          onClose={() => setAsking(null)}
        >
          거절하면 되돌릴 수 없어요. 사유는 손님에게 그대로 보여요.
        </ReasonDialog>
      )}
      {can('CANCEL') && (
        <ReasonDialog
          open={asking === 'CANCEL'}
          title="예약을 취소할까요?"
          reasonLabel="취소 사유"
          confirmLabel="예약 취소"
          pending={pending === 'CANCEL'}
          warnOnLeave
          onConfirm={(text) => void process('CANCEL', '/cancellation', '예약을 취소했어요.', { reason: text })}
          onClose={() => setAsking(null)}
        >
          취소하면 되돌릴 수 없어요. 사유는 손님에게 그대로 보여요.
        </ReasonDialog>
      )}
    </>
  );
}

/** 지금 할 수 있는 처리의 기한 (008 H-08) */
function Due({ booking }: { booking: Booking }) {
  const { availableActions, hostCancelDueAt, noShowDueAt, noShowWithdrawDueAt, rejectDueAt, status } = booking;
  const can = (action: Action) => availableActions.includes(action);
  if (status === 'REQUESTED') {
    // 자동 거절은 10분마다 돌아 기한이 지난 뒤에도 잠시 신청됨으로 남음 (008 FR-005)
    return can('REJECT') && rejectDueAt ? (
      <span className="font-bold text-warning">
        {`${formatAdminDateTime(rejectDueAt)}까지 처리하지 않으면 자동으로 거절돼요.`}
      </span>
    ) : (
      <span className="font-bold text-warning">처리 기한이 지나 곧 거절로 바뀌어요.</span>
    );
  }
  const dues: [Action, string | null, string][] = [
    ['CANCEL', hostCancelDueAt, '취소할'],
    ['MARK_NO_SHOW', noShowDueAt, '노쇼로 표시할'],
    ['WITHDRAW_NO_SHOW', noShowWithdrawDueAt, '철회할'],
  ];
  const due = dues.find(([action]) => can(action));
  return due?.[1] ? (
    <span className="text-text-muted">{`${formatAdminDateTime(due[1])}까지 ${due[2]} 수 있어요.`}</span>
  ) : null;
}
