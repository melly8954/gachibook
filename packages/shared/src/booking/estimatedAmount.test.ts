import { expect, it } from 'vitest';

import { estimatedAmount } from './estimatedAmount';

it.each([
  [45000, 1, 45000],
  [45000, 3, 135000],
  [0, 4, 0],
])('1인당 %i원에 %i명이면 %i원이다', (unitPrice, people, amount) => {
  expect(estimatedAmount(unitPrice, people)).toBe(amount);
});
