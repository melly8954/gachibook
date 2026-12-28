import { expect, it } from 'vitest';

import { shortSidoName, toggleRegion } from './regions';

it.each([
  ['서울특별시', '서울'],
  ['부산광역시', '부산'],
  ['세종특별자치시', '세종'],
  ['경기도', '경기'],
  ['전북특별자치도', '전북'],
  ['제주특별자치도', '제주'],
  ['충청북도', '충북'],
  ['경상남도', '경남'],
])('시·도의 짧은 이름: %s → %s', (name, expected) => {
  expect(shortSidoName(name)).toBe(expected);
});

it('한 시·도에서는 전체와 시·군·구 가운데 나중에 고른 쪽만 남는다', () => {
  const district = toggleRegion({ sido: ['26'], regionCode: ['11440'] }, '11140');
  expect(district).toEqual({ sido: ['26'], regionCode: ['11440', '11140'] });
  const whole = toggleRegion(district, '11');
  expect(whole).toEqual({ sido: ['26', '11'], regionCode: [] });
  expect(toggleRegion(whole, '11440')).toEqual({ sido: ['26'], regionCode: ['11440'] });
  expect(toggleRegion(whole, '26')).toEqual({ sido: ['11'], regionCode: [] });
});
