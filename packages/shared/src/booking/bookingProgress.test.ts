import { describe, expect, it } from 'vitest';

import { bookingProgress } from './bookingProgress';

const SESSIONS = ['2027-01-04', '2027-01-11', '2027-01-18'].map((date) => `${date}T14:00:00+09:00`);
const at = (date: string) => new Date(`${date}T15:00:00+09:00`);
const booking = {
  status: 'CONFIRMED' as const,
  sessionStartAts: SESSIONS,
  rejectDueAt: null,
  availableActions: ['CANCEL'],
};

describe('예약 상세의 상태 상자 (008 contracts/screens.md 2장)', () => {
  it('신청됨은 확정을 기다리는 단계이고 자동 거절 기한을 알린다', () => {
    const requested = { ...booking, status: 'REQUESTED' as const, rejectDueAt: '2027-01-02T14:00:00+09:00' };
    expect(bookingProgress(requested, at('2027-01-01'))).toMatchObject({
      doneSteps: 1,
      body: '1월 2일 (토) 오후 2:00까지 확정되지 않으면 자동으로 거절돼요.',
      session: { name: '첫 회차', startAt: SESSIONS[0] },
      nextOrder: 0,
    });
    expect(bookingProgress({ ...requested, availableActions: [] }, at('2027-01-03')).body).toBe(
      '처리 기한이 지나 곧 거절로 바뀌어요.',
    );
  });

  it('확정됨은 지난 회차에 따라 다음 회차를 알린다', () => {
    expect(bookingProgress(booking, at('2027-01-01'))).toMatchObject({ title: '예약이 확정됐어요', nextOrder: 0 });
    expect(bookingProgress(booking, at('2027-01-11'))).toMatchObject({
      doneSteps: 2,
      title: '다음은 3회차예요',
      body: '3회 가운데 2회를 마쳤어요.',
      session: { name: '다음 회차', startAt: SESSIONS[2] },
      pastCount: 2,
      nextOrder: 2,
    });
    expect(bookingProgress(booking, at('2027-01-18'))).toMatchObject({
      title: '모든 회차가 끝났어요',
      session: { name: '마지막 회차' },
      nextOrder: null,
    });
  });

  it('완료는 세 단계를 모두 마친 모습이다', () => {
    expect(bookingProgress({ ...booking, status: 'COMPLETED' }, at('2027-02-01'))).toMatchObject({
      doneSteps: 3,
      nextOrder: null,
    });
  });

  it.each(['REJECTED', 'CANCELLED_BY_GUEST', 'CANCELLED_BY_HOST', 'NO_SHOW'] as const)(
    '%s는 단계와 다음 회차를 보이지 않는다',
    (status) => {
      expect(bookingProgress({ ...booking, status }, at('2027-01-01'))).toMatchObject({
        doneSteps: null,
        nextOrder: null,
      });
    },
  );

  it('단회형은 회차 대신 일시로 부른다', () => {
    const single = { ...booking, sessionStartAts: SESSIONS.slice(0, 1) };
    expect(bookingProgress(single, at('2027-01-01')).session.name).toBe('일시');
  });
});
