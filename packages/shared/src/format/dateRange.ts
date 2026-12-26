import { kstDateAfter } from './date';

export type QuickDate = 'today' | 'weekend' | 'nextWeek';

export const QUICK_DATES: readonly { value: QuickDate; label: string }[] = [
  { value: 'today', label: '오늘' },
  { value: 'weekend', label: '이번 주말' },
  { value: 'nextWeek', label: '다음 주' },
];

/** 날짜 빠른 선택을 KST 날짜 두 개로 바꾼다. 한 주는 월요일부터이고 양 끝을 포함한다 (007 research R10) */
export function quickDateRange(quick: QuickDate, now: Date = new Date()): { dateFrom: string; dateTo: string } {
  const weekday = new Date(`${kstDateAfter(0, now)}T00:00:00Z`).getUTCDay();
  // 일요일을 한 주의 끝으로 셈
  const untilSunday = (7 - weekday) % 7;
  const range = (from: number, to: number) => ({ dateFrom: kstDateAfter(from, now), dateTo: kstDateAfter(to, now) });
  switch (quick) {
    case 'today':
      return range(0, 0);
    case 'weekend':
      return range(Math.max(untilSunday - 1, 0), untilSunday);
    case 'nextWeek':
      return range(untilSunday + 1, untilSunday + 7);
  }
}
