import { expect, it } from 'vitest';

import { fitCount } from './fitCount';

it('모두 들어가면 다 보이고, 넘치면 더 보기 버튼이 들어갈 만큼만 보인다', () => {
  const widths = [100, 100, 100];
  expect(fitCount(widths, 316, 60, 8)).toBe(3);
  expect(fitCount(widths, 315, 60, 8)).toBe(2);
  expect(fitCount(widths, 275, 60, 8)).toBe(1);
  expect(fitCount(widths, 50, 60, 8)).toBe(1);
  expect(fitCount([], 50, 60, 8)).toBe(0);
});
