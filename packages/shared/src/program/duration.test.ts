import { expect, it } from 'vitest';

import { formatDuration } from './duration';

it.each([
  [50, '50분'],
  [60, '1시간'],
  [120, '2시간'],
  [150, '2시간 30분'],
])('소요 시간 %i분 → %s', (minutes, expected) => {
  expect(formatDuration(minutes)).toBe(expected);
});
