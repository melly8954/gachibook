import { RECENT_SEARCHES_KEY } from '@gachibook/shared';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { AreaProvider } from '@/lib/area/AreaProvider';

import { SearchBox } from './SearchBox';

const onSearch = vi.fn();
const saved = () => JSON.parse(localStorage.getItem(RECENT_SEARCHES_KEY) ?? '[]');

beforeEach(() => {
  onSearch.mockClear();
  localStorage.setItem(RECENT_SEARCHES_KEY, '["목공","도자기"]');
});

afterEach(() => {
  vi.restoreAllMocks();
  cleanup();
  localStorage.clear();
});

function open() {
  render(
    <AreaProvider area="customer">
      <SearchBox keyword="" onSearch={onSearch} />
    </AreaProvider>,
  );
  const input = screen.getByRole('searchbox');
  fireEvent.focus(input);
  return input;
}

it('누르면 최근 검색어를 보이고, 고르면 바로 검색해 맨 앞으로 옮긴다', () => {
  open();
  fireEvent.click(screen.getByRole('button', { name: '도자기' }));
  expect(onSearch).toHaveBeenCalledWith('도자기');
  expect(saved()).toEqual(['도자기', '목공']);
  expect(screen.queryByText('최근 검색어')).toBeNull();
});

it('검색하면 공백을 정리해 넣고, 빈 검색어는 넣지 않는다', () => {
  const input = open();
  fireEvent.change(input, { target: { value: '  목공  원데이 ' } });
  fireEvent.submit(input);
  expect(onSearch).toHaveBeenLastCalledWith('목공 원데이');
  expect(saved()).toEqual(['목공 원데이', '목공', '도자기']);

  fireEvent.change(input, { target: { value: ' ' } });
  fireEvent.submit(input);
  expect(onSearch).toHaveBeenLastCalledWith('');
  expect(saved()).toHaveLength(3);
});

it('하나씩 지우고 모두 지우며, 하나도 없으면 목록을 띄우지 않는다', () => {
  const input = open();
  fireEvent.click(screen.getByRole('button', { name: '목공 지우기' }));
  expect(saved()).toEqual(['도자기']);
  fireEvent.click(screen.getByRole('button', { name: '모두 지우기' }));
  expect(saved()).toEqual([]);
  expect(screen.queryByText('최근 검색어')).toBeNull();

  fireEvent.blur(input);
  fireEvent.focus(input);
  expect(screen.queryByText('최근 검색어')).toBeNull();
});

it('저장이 막힌 브라우저에서도 검색은 된다', () => {
  vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
    throw new Error('막힘');
  });
  vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
    throw new Error('막힘');
  });
  const input = open();
  fireEvent.change(input, { target: { value: '목공' } });
  fireEvent.submit(input);
  expect(onSearch).toHaveBeenCalledWith('목공');
});
