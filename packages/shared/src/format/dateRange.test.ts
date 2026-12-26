import { describe, expect, it } from 'vitest';

import { quickDateRange } from './dateRange';

// 2027-01-04는 월요일. 시각은 KST로 그날의 처음과 끝 가까이를 골라 기기 시간대로 계산하면 틀리게 둠
describe('날짜 빠른 선택 (007 research R10)', () => {
  it.each([
    ['월요일', '2027-01-03T15:00:00Z', '2027-01-04', ['2027-01-09', '2027-01-10'], ['2027-01-11', '2027-01-17']],
    ['토요일', '2027-01-09T14:59:59Z', '2027-01-09', ['2027-01-09', '2027-01-10'], ['2027-01-11', '2027-01-17']],
    ['일요일', '2027-01-09T15:00:00Z', '2027-01-10', ['2027-01-10', '2027-01-10'], ['2027-01-11', '2027-01-17']],
    ['연말', '2026-12-31T03:00:00Z', '2026-12-31', ['2027-01-02', '2027-01-03'], ['2027-01-04', '2027-01-10']],
  ])('%s', (_, now, today, weekend, nextWeek) => {
    const at = new Date(now);
    expect(quickDateRange('today', at)).toEqual({ dateFrom: today, dateTo: today });
    expect(quickDateRange('weekend', at)).toEqual({ dateFrom: weekend[0], dateTo: weekend[1] });
    expect(quickDateRange('nextWeek', at)).toEqual({ dateFrom: nextWeek[0], dateTo: nextWeek[1] });
  });
});
