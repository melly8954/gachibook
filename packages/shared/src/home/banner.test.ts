import { expect, it } from 'vitest';

import { bannerAt, bannerPath, bannerSlot, isBannerRatio, stepBanner } from './banner';

it('마지막 다음은 처음이고 처음 앞은 마지막이다', () => {
  expect(stepBanner(0, 1, 3)).toBe(1);
  expect(stepBanner(2, 1, 3)).toBe(0);
  expect(stepBanner(0, -1, 3)).toBe(2);
  expect(stepBanner(1, 1, 2)).toBe(0);
});

it('복제본의 자리에서 원래 배너를 찾는다', () => {
  // 세 장이면 자리는 [3의 복제, 1, 2, 3, 1의 복제]
  expect([0, 1, 2, 3, 4].map((slot) => bannerAt(slot, 3))).toEqual([2, 0, 1, 2, 0]);
  expect([0, 1, 2].map(bannerSlot)).toEqual([1, 2, 3]);
});

it('연결 대상의 종류마다 갈 곳이 있고, 연결하지 않았으면 없다', () => {
  expect(bannerPath({ type: 'PROGRAM', id: 12 })).toBe('/programs/12');
  expect(bannerPath({ type: 'CATEGORY', id: 1 })).toBe('/programs?categoryId=1');
  expect(bannerPath({ type: 'NOTICE', id: 7 })).toBe('/notices/7');
  expect(bannerPath({ type: 'NONE', id: null })).toBeNull();
});

it('가로 2:1에서 1% 넘게 차이 나면 맞지 않는다', () => {
  expect(isBannerRatio(1600, 800)).toBe(true);
  expect(isBannerRatio(1600, 793)).toBe(true);
  expect(isBannerRatio(1600, 790)).toBe(false);
  expect(isBannerRatio(1600, 900)).toBe(false);
  expect(isBannerRatio(800, 1600)).toBe(false);
});
