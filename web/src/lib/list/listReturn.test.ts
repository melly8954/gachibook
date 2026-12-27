import { cleanup, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { lastListHref, returnToList, useListReturn } from './listReturn';

const scrollTo = vi.fn();

const visit = (url: string, y: number) => {
  window.history.replaceState(null, '', url);
  const list = renderHook(() => useListReturn(true));
  vi.stubGlobal('scrollY', y);
  window.dispatchEvent(new Event('scroll'));
  list.unmount();
};

beforeEach(() => vi.stubGlobal('scrollTo', scrollTo));
afterEach(() => {
  cleanup();
  sessionStorage.clear();
  vi.unstubAllGlobals();
  vi.clearAllMocks();
});

it('보던 목록의 조건으로 돌아가는 주소를 준다', () => {
  expect(lastListHref('/admin/hosts')).toBe('/admin/hosts');
  visit('/admin/hosts?status=ACTIVE&page=2', 0);
  expect(lastListHref('/admin/hosts')).toBe('/admin/hosts?status=ACTIVE&page=2');
  expect(lastListHref('/admin/operators')).toBe('/admin/operators');
});

it('주소에 정해 둔 조건과 다른 목록을 봤으면 그 조건을 쓰지 않는다', () => {
  visit('/admin/terms?type=SERVICE&page=2', 0);
  expect(lastListHref('/admin/terms?type=SERVICE')).toBe('/admin/terms?type=SERVICE&page=2');
  expect(lastListHref('/admin/terms?type=PRIVACY')).toBe('/admin/terms?type=PRIVACY');
});

it('화면을 옮긴 뒤의 스크롤은 목록의 자리로 저장하지 않는다', () => {
  window.history.replaceState(null, '', '/admin/hosts');
  renderHook(() => useListReturn(true));
  vi.stubGlobal('scrollY', 300);
  window.dispatchEvent(new Event('scroll'));
  window.history.replaceState(null, '', '/admin/hosts/1');
  vi.stubGlobal('scrollY', 0);
  window.dispatchEvent(new Event('scroll'));
  expect(JSON.parse(sessionStorage.getItem('gb_list:/admin/hosts')!)).toEqual({ search: '', y: 300 });
});

it('돌아가는 링크로 열었을 때만 목록이 그려진 뒤 보던 자리로 되돌린다', () => {
  visit('/admin/hosts', 300);
  renderHook(() => useListReturn(true)).unmount();
  expect(scrollTo).not.toHaveBeenCalled();

  returnToList('/admin/hosts');
  const list = renderHook(({ ready }) => useListReturn(ready), { initialProps: { ready: false } });
  expect(scrollTo).not.toHaveBeenCalled();
  list.rerender({ ready: true });
  expect(scrollTo).toHaveBeenCalledExactlyOnceWith(0, 300);
});
