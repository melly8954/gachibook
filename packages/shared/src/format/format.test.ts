import { describe, expect, it } from 'vitest';

import { formatAdminDateTime, formatDateTime, formatDay } from './dateTime';
import { formatMoney } from './money';
import { formatPrice } from './price';

const NOW = new Date('2026-07-01T00:00:00+09:00');

// vitest.config.ts가 기기 시간대를 KST가 아닌 값으로 둔다
describe('일시 표기', () => {
  it('기기 시간대가 KST가 아니다', () => {
    expect(new Date('2026-12-20T14:00:00+09:00').getHours()).not.toBe(14);
  });

  it('손님 화면은 올해 일시에 연도를 붙이지 않는다', () => {
    expect(formatDateTime('2026-12-20T14:00:00+09:00', NOW)).toBe('12월 20일 (일) 오후 2:00');
    expect(formatDateTime('2026-12-20T05:00:00Z', NOW)).toBe('12월 20일 (일) 오후 2:00');
  });

  it.each([
    ['2026-03-02T00:05:00+09:00', '3월 2일 (월) 오전 12:05'],
    ['2026-03-02T12:00:00+09:00', '3월 2일 (월) 오후 12:00'],
    ['2026-03-02T09:30:00+09:00', '3월 2일 (월) 오전 9:30'],
  ])('%s → %s', (value, expected) => {
    expect(formatDateTime(value, NOW)).toBe(expected);
  });

  it('다른 해의 일시에는 연도를 붙인다', () => {
    expect(formatDateTime('2027-01-03T14:00:00+09:00', NOW)).toBe('2027년 1월 3일 (일) 오후 2:00');
  });

  it('올해인지는 KST로 판단한다', () => {
    const newYearInKst = new Date('2026-12-31T15:30:00Z');

    expect(formatDateTime('2027-01-01T10:00:00+09:00', newYearInKst)).toBe('1월 1일 (금) 오전 10:00');
    expect(formatDateTime('2026-12-31T10:00:00+09:00', newYearInKst)).toBe('2026년 12월 31일 (목) 오전 10:00');
    expect(formatDay('2026-12-31T15:00:00Z', newYearInKst)).toBe('1월 1일');
    expect(formatDay('2026-12-31T14:59:00Z', newYearInKst)).toBe('2026년 12월 31일');
  });

  it('관리 화면은 숫자 형식이다', () => {
    expect(formatAdminDateTime('2026-12-20T14:00:00+09:00')).toBe('2026-12-20 14:00');
    expect(formatAdminDateTime('2026-03-02T00:05:00+09:00')).toBe('2026-03-02 00:05');
  });
});

describe('금액 표기', () => {
  it.each([
    [45000, '45,000원'],
    [1234567, '1,234,567원'],
    [900, '900원'],
  ])('%i → %s', (value, expected) => {
    expect(formatMoney(value)).toBe(expected);
  });
});

describe('프로그램 가격 표기', () => {
  it.each([
    [0, '무료'],
    [45000, '45,000원'],
  ])('%i → %s', (value, expected) => {
    expect(formatPrice(value)).toBe(expected);
  });
});
