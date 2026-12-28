import { expect, it } from 'vitest';

import { hostSummary } from './hostSummary';

it('프로그램 수와 활동을 시작한 달을 한 줄로 적고, 셀 것이 없으면 달만 적는다', () => {
  expect(hostSummary('2026-12', 3)).toBe('프로그램 3개 · 2026년 12월부터 활동');
  expect(hostSummary('2027-01', 0)).toBe('2027년 1월부터 활동');
  expect(hostSummary('2027-01', undefined)).toBe('2027년 1월부터 활동');
});
