import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { AreaProvider } from '@/lib/area/AreaProvider';

import { CursorList, type CursorPage } from './CursorList';

const fetchNextPage = vi.fn();

beforeEach(() => fetchNextPage.mockClear());

afterEach(cleanup);

function show(pages: string[][], hasNextPage: boolean, isFetchNextPageError = false) {
  const query = {
    data: { pages: pages.map((items) => ({ items, nextCursor: null, totalElements: 5 })), pageParams: [] },
    error: null,
    hasNextPage,
    isFetchingNextPage: false,
    isFetchNextPageError,
    fetchNextPage,
    refetch: vi.fn(),
  } as unknown as UseInfiniteQueryResult<InfiniteData<CursorPage<string>>>;
  render(
    <AreaProvider area="customer">
      <CursorList query={query} itemKey={(item) => item} renderItem={(item) => item} empty="빈 안내" endText="다 봤어요" />
    </AreaProvider>,
  );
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

it('더 있으면 본 개수와 더보기를 보이고, 눌러야 이어 부른다', () => {
  show([['가', '나']], true);
  expect(screen.getByText('5개 중 2개를 봤어요')).toBeTruthy();
  expect(fetchNextPage).not.toHaveBeenCalled();
  fireEvent.click(screen.getByRole('button', { name: '더보기' }));
  expect(fetchNextPage).toHaveBeenCalledOnce();
});

it('이어 부르지 못하면 다시 시도할 수 있다', () => {
  show([['가']], true, true);
  fireEvent.click(screen.getByRole('button', { name: '다시 시도' }));
  expect(fetchNextPage).toHaveBeenCalledOnce();
});

it('이어 부른 목록이 끝나면 끝을 알리고, 처음에 다 보인 목록에는 두지 않는다', () => {
  show([['가'], ['나']], false);
  expect(screen.getByText('다 봤어요')).toBeTruthy();
  cleanup();
  show([['가', '나']], false);
  expect(screen.queryByText('다 봤어요')).toBeNull();
});
