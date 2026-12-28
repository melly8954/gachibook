import { expect, it } from 'vitest';

import { appliedConditions } from './appliedConditions';
import { changeConditions, parseConditions, toSearch } from './searchParams';

const NAMES = {
  hosts: [{ id: 7, activityName: '흙과손' }],
  categories: [{ id: 1, name: '공예', icon: 'AMPHORA' as const }],
  regions: [
    { sido: '11', name: '서울특별시', regions: [{ regionCode: '11140', name: '중구' }] },
    { sido: '26', name: '부산광역시', regions: [{ regionCode: '26110', name: '중구' }] },
  ],
  priceRanges: [{ id: 3, lowerBound: 30_000, upperBound: 50_000 }],
};

it('걸린 조건을 모두 보이고, 이름이 같은 구는 시·도로 구분하며, 하나씩 해제한다', () => {
  const search =
    'keyword=a&hostId=7&categoryId=1&sido=26&regionCode=11140&type=COURSE&level=INTRO&priceRangeId=3&bookableOnly=true';
  let conditions = parseConditions(new URLSearchParams(search));
  const read = () =>
    appliedConditions(conditions, NAMES, (changes) => {
      conditions = changeConditions(conditions, changes);
    });
  expect(toSearch(conditions)).toBe(search);
  const applied = read();
  expect(applied.map(({ label }) => label)).toEqual([
    '"a"', '호스트: 흙과손', '공예', '서울 중구', '부산 전체', '과정형', '입문', '3만~5만 원', '예약 가능한 것만',
  ]);
  applied.slice(1).forEach(({ onRemove }) => onRemove());
  expect(toSearch(conditions)).toBe('keyword=a');
});
