import { kstDateAfter } from '@gachibook/shared';

/** 예약 목록에서 한 번에 고르는 기간 (008 H-07). 한 주는 월요일부터이고 양 끝을 포함한다 */
export const PERIOD_LABELS = { today: '오늘', week: '이번 주', month: '이번 달' };
export type Period = keyof typeof PERIOD_LABELS;

/** 기간을 KST 날짜 두 개로 바꾼다 */
export function periodRange(period: Period, now: Date = new Date()): { from: string; to: string } {
  const today = kstDateAfter(0, now);
  switch (period) {
    case 'today':
      return { from: today, to: today };
    case 'week': {
      // 일요일을 한 주의 끝으로 셈
      const untilSunday = (7 - new Date(`${today}T00:00:00Z`).getUTCDay()) % 7;
      return { from: kstDateAfter(untilSunday - 6, now), to: kstDateAfter(untilSunday, now) };
    }
    case 'month': {
      const [year, month] = today.split('-').map(Number);
      const last = new Date(Date.UTC(year, month, 0)).toISOString().slice(0, 10);
      return { from: `${today.slice(0, 8)}01`, to: last };
    }
  }
}

/** 날짜 두 개가 어느 기간인지. 직접 고른 날짜면 null이다 */
export const findPeriod = (from: string, to: string, now?: Date): Period | null =>
  (Object.keys(PERIOD_LABELS) as Period[]).find((period) => {
    const range = periodRange(period, now);
    return range.from === from && range.to === to;
  }) ?? null;
