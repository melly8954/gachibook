import { formatDateTime } from '../format/dateTime';

/** 상태 상자에 차례로 보이는 단계 (008 C-06) */
export const BOOKING_STEPS = ['신청', '확정', '참여'] as const;

type BookingState = {
  status:
    | 'REQUESTED'
    | 'CONFIRMED'
    | 'REJECTED'
    | 'CANCELLED_BY_GUEST'
    | 'CANCELLED_BY_HOST'
    | 'COMPLETED'
    | 'NO_SHOW';
  /** 시간 순서 */
  sessionStartAts: readonly string[];
  rejectDueAt: string | null;
  availableActions: readonly string[];
};

export type BookingProgress = {
  /** 마친 단계의 수. 그다음이 지금 단계다. 단계를 보이지 않는 상태면 null */
  doneSteps: number | null;
  title: string;
  body: string | null;
  /** 상자에 보일 회차 */
  session: { name: string; startAt: string };
  /** 이미 시작한 회차의 수 */
  pastCount: number;
  /** 다음 회차의 순서(0부터). 표시하지 않는 상태거나 남은 회차가 없으면 null */
  nextOrder: number | null;
};

const CLOSED_TITLES = {
  REJECTED: '예약이 거절됐어요',
  CANCELLED_BY_GUEST: '예약을 취소했어요',
  CANCELLED_BY_HOST: '호스트가 예약을 취소했어요',
  NO_SHOW: '참여하지 않은 예약이에요',
};

/** 손님의 예약 상세가 상태 상자와 회차에 보일 내용 (008 C-06, contracts/screens.md 2장) */
export function bookingProgress(booking: BookingState, now: Date = new Date()): BookingProgress {
  const { availableActions, rejectDueAt, sessionStartAts, status } = booking;
  const count = sessionStartAts.length;
  const pastCount = sessionStartAts.filter((startAt) => new Date(startAt) <= now).length;
  const first = { name: count === 1 ? '일시' : '첫 회차', startAt: sessionStartAts[0]! };
  const last = { name: count === 1 ? '일시' : '마지막 회차', startAt: sessionStartAts[count - 1]! };
  switch (status) {
    case 'REQUESTED': {
      // 기한이 지나도 자동 거절이 처리될 때까지는 신청됨으로 옴
      const isWaiting = availableActions.includes('CANCEL') && rejectDueAt !== null;
      return {
        doneSteps: 1,
        title: '호스트의 확정을 기다리고 있어요',
        body: isWaiting
          ? `${formatDateTime(rejectDueAt, now)}까지 확정되지 않으면 자동으로 거절돼요.`
          : '처리 기한이 지나 곧 거절로 바뀌어요.',
        session: first,
        pastCount,
        nextOrder: pastCount === 0 ? 0 : null,
      };
    }
    case 'CONFIRMED':
      if (pastCount === 0) {
        return { doneSteps: 2, title: '예약이 확정됐어요', body: null, session: first, pastCount, nextOrder: 0 };
      }
      if (pastCount < count) {
        return {
          doneSteps: 2,
          title: `다음은 ${pastCount + 1}회차예요`,
          body: `${count}회 가운데 ${pastCount}회를 마쳤어요.`,
          session: { name: '다음 회차', startAt: sessionStartAts[pastCount]! },
          pastCount,
          nextOrder: pastCount,
        };
      }
      return { doneSteps: 2, title: '모든 회차가 끝났어요', body: null, session: last, pastCount, nextOrder: null };
    case 'COMPLETED':
      return {
        doneSteps: BOOKING_STEPS.length,
        title: '모든 회차가 끝났어요',
        body: '함께해 주셔서 고마워요.',
        session: last,
        pastCount,
        nextOrder: null,
      };
    default:
      return { doneSteps: null, title: CLOSED_TITLES[status], body: null, session: first, pastCount, nextOrder: null };
  }
}
