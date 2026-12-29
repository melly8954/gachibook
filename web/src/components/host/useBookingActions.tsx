'use client';

import type { components } from '@gachibook/api-types';
import { STATUS_LABELS } from '@gachibook/shared';
import { useState } from 'react';

import { ReasonDialog } from '@/components/feedback/ReasonDialog';
import { useProcess } from '@/lib/api/useProcess';
import { HOST_BOOKINGS_API, PENDING_BOOKINGS_API } from '@/lib/host/bookings';

export type BookingAction = components['schemas']['HostBookingDetail']['availableActions'][number];

/** 호스트의 예약 처리. 거절과 취소는 사유를 받는다 (008 FR-004, FR-006, FR-014) */
export const BOOKING_ACTIONS = {
  CONFIRM: { label: '확정', path: 'confirmation', done: '예약을 확정했어요.' },
  REJECT: { label: '거절', path: 'rejection', done: '예약을 거절했어요.' },
  CANCEL: { label: '호스트 취소', path: 'cancellation', done: '예약을 취소했어요.' },
  MARK_NO_SHOW: { label: '노쇼로 표시', path: 'no-show', done: '노쇼로 표시했어요.' },
  WITHDRAW_NO_SHOW: { label: '노쇼 철회', path: 'no-show-withdrawal', done: '노쇼 표시를 철회했어요.' },
} satisfies Record<BookingAction, { label: string; path: string; done: string }>;

const REASON_DIALOGS = {
  REJECT: { title: '예약을 거절할까요?', reasonLabel: '거절 사유', confirmLabel: '예약 거절', result: '거절하면' },
  CANCEL: { title: '예약을 취소할까요?', reasonLabel: '취소 사유', confirmLabel: '예약 취소', result: '취소하면' },
};
type ReasonAction = keyof typeof REASON_DIALOGS;

const needsReason = (action: BookingAction): action is ReasonAction => action in REASON_DIALOGS;

/**
 * 예약 목록(H-07)과 예약 상세(H-08)가 함께 쓰는 예약 처리. LeaveScope 안에서 쓴다
 *
 * @param reload 처리한 뒤 대기 건수와 함께 다시 읽을 데이터의 키
 */
export function useBookingActions(reload: string) {
  const { run, pending } = useProcess<BookingAction>({
    reload: [reload, PENDING_BOOKINGS_API],
    statusLabels: STATUS_LABELS.booking,
    staleCodes: ['BOOKING_DEADLINE_PASSED'],
  });
  const [asked, setAsked] = useState<{ id: number; action: ReasonAction } | null>(null);
  const [isOpen, setOpen] = useState(false);

  const process = async (id: number, action: BookingAction, json?: { reason: string }) => {
    const { path, done } = BOOKING_ACTIONS[action];
    const processed = await run(action, `${HOST_BOOKINGS_API}/${id}/${path}`, done, { json });
    // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음. 실패했으면 다시 열 때 쓰던 사유가 남음
    setOpen(false);
    if (processed) {
      setAsked(null);
    }
  };

  const dialog = asked && REASON_DIALOGS[asked.action];
  return {
    pending,
    /** 처리하거나, 사유가 필요하면 사유 창을 연다 */
    start: (id: number, action: BookingAction) => {
      if (needsReason(action)) {
        setAsked({ id, action });
        setOpen(true);
      } else {
        void process(id, action);
      }
    },
    reasonDialog: asked && dialog && (
      <ReasonDialog
        key={`${asked.id}-${asked.action}`}
        open={isOpen}
        title={dialog.title}
        reasonLabel={dialog.reasonLabel}
        confirmLabel={dialog.confirmLabel}
        pending={pending === asked.action}
        warnOnLeave
        onConfirm={(reason) => void process(asked.id, asked.action, { reason })}
        onClose={() => setOpen(false)}
      >
        {`${dialog.result} 되돌릴 수 없어요. 사유는 손님에게 그대로 보여요.`}
      </ReasonDialog>
    ),
  };
}
