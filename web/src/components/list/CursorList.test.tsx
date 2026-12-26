import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { CursorList, type CursorPage } from './CursorList';

const fetchNextPage = vi.fn();

// 목록 끝이 늘 화면 안에 있는 것으로 다룸
class VisibleObserver {
  constructor(private readonly notify: (entries: { isIntersecting: boolean }[]) => void) {}
  observe() {
    this.notify([{ isIntersecting: true }]);
  }
  disconnect() {}
}

beforeEach(() => {
  fetchNextPage.mockClear();
  vi.stubGlobal('IntersectionObserver', VisibleObserver);
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function show(pages: string[][], hasNextPage: boolean, isFetchNextPageError = false) {
  const query = {
    data: { pages: pages.map((items) => ({ items, nextCursor: null, totalElements: 3 })), pageParams: [] },
    error: null,
    hasNextPage,
    isFetchingNextPage: false,
    isFetchNextPageError,
    fetchNextPage,
    refetch: vi.fn(),
  } as unknown as UseInfiniteQueryResult<InfiniteData<CursorPage<string>>>;
  render(<CursorList query={query} itemKey={(item) => item} renderItem={(item) => item} empty="빈 안내" />);
}

it('이어 부르는 사이에 자리가 바뀌어 두 쪽에 든 항목은 한 번만 보인다', () => {
  show([['가', '나'], ['나', '다']], false);
  expect(screen.getAllByRole('listitem').map((item) => item.textContent)).toEqual(['가', '나', '다']);
});

it('첫 쪽이 비어도 다음 쪽이 있으면 빈 안내 대신 이어 부른다', () => {
  show([[]], true);
  expect(screen.queryByText('빈 안내')).toBeNull();
  expect(fetchNextPage).toHaveBeenCalled();
});

it('다음 쪽이 없고 비었으면 빈 안내를 보인다', () => {
  show([[], []], false);
  expect(screen.getByText('빈 안내')).toBeTruthy();
});
