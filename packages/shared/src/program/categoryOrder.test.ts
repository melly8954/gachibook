import { expect, it } from 'vitest';

import { categoryOrder } from './categoryOrder';

it('카테고리의 순서를 찾고, 목록에 없거나 아직 받지 못했으면 0이다', () => {
  const categories = [{ id: 7 }, { id: 3 }];
  expect(categoryOrder(categories, 3)).toBe(1);
  expect(categoryOrder(categories, 9)).toBe(0);
  expect(categoryOrder(undefined, 3)).toBe(0);
});
