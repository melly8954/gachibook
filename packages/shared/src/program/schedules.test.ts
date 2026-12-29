import { expect, it } from 'vitest';

import { groupSchedulesByMonth } from './schedules';

const NOW = new Date('2026-12-29T00:00:00Z');
const schedule = (id: number, ...sessions: string[]) => ({ id, sessions });

it('첫 회차의 KST 달로 묶고, 해가 바뀌는 달에만 연도를 붙인다 (007 C-03)', () => {
  const months = groupSchedulesByMonth(
    [
      schedule(1, '2026-12-31T23:30:00+09:00', '2027-01-07T23:30:00+09:00'),
      // UTC로는 아직 12월임
      schedule(2, '2027-01-01T00:30:00+09:00'),
      schedule(3, '2027-01-20T14:00:00+09:00'),
      schedule(4, '2027-03-02T14:00:00+09:00'),
    ],
    NOW,
  );
  expect(months.map(({ name, schedules }) => [name, schedules.map(({ id }) => id)])).toEqual([
    ['12월', [1]],
    ['2027년 1월', [2, 3]],
    ['3월', [4]],
  ]);
});

it('일정이 없으면 빈 목록이다', () => {
  expect(groupSchedulesByMonth([], NOW)).toEqual([]);
});
