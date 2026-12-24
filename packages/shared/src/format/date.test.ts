import { describe, expect, it } from 'vitest';

import { formatAdminDate, formatDate, kstDateAfter } from './date';

// vitest.config.ts가 기기 시간대를 KST보다 늦은 값으로 두므로, 시각으로 바꿔 계산하면 하루 밀린다
describe('시각이 없는 날짜 표기 (003 research R11)', () => {
  it.each([
    ['2027-01-15', '2027년 1월 15일'],
    ['2026-12-01', '2026년 12월 1일'],
  ])('손님 화면은 연도를 늘 붙인다: %s → %s', (value, expected) => {
    expect(formatDate(value)).toBe(expected);
  });

  it('관리 화면은 숫자 형식이다', () => {
    expect(formatAdminDate('2027-01-15')).toBe('2027-01-15');
  });
});

describe('KST로 며칠 뒤의 날짜', () => {
  it.each([
    ['2026-12-31T14:59:59Z', 0, '2026-12-31'],
    ['2026-12-31T15:00:00Z', 0, '2027-01-01'],
    ['2026-12-25T01:00:00Z', 7, '2027-01-01'],
  ])('%s의 %i일 뒤 → %s', (now, days, expected) => {
    expect(kstDateAfter(days, new Date(now))).toBe(expected);
  });
});
