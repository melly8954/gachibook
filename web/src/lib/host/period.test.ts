import { expect, it } from 'vitest';

import { findPeriod, periodRange } from './period';

// 한국 시각 2027-01-31(일) 00:30
const SUNDAY = new Date('2027-01-30T15:30:00Z');

it('한 주는 월요일부터 일요일까지이고 한국 날짜로 센다', () => {
  expect(periodRange('today', SUNDAY)).toEqual({ from: '2027-01-31', to: '2027-01-31' });
  expect(periodRange('week', SUNDAY)).toEqual({ from: '2027-01-25', to: '2027-01-31' });
  expect(periodRange('week', new Date('2027-01-31T15:30:00Z'))).toEqual({ from: '2027-02-01', to: '2027-02-07' });
});

it('한 달은 1일부터 마지막 날까지다', () => {
  expect(periodRange('month', SUNDAY)).toEqual({ from: '2027-01-01', to: '2027-01-31' });
  expect(periodRange('month', new Date('2028-02-10T03:00:00Z'))).toEqual({ from: '2028-02-01', to: '2028-02-29' });
});

it('날짜로 고른 기간을 알아보고, 직접 고른 날짜는 구분한다', () => {
  expect(findPeriod('2027-01-25', '2027-01-31', SUNDAY)).toBe('week');
  expect(findPeriod('2027-01-25', '', SUNDAY)).toBeNull();
});
