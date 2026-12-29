import { RECENT_SEARCHES_KEY } from '@gachibook/shared';
import { act, cleanup, fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea } from '@/lib/testing';

import { SearchBox } from './SearchBox';

const onSearch = vi.fn();
const onHost = vi.fn();
const list = { host: undefined, onType: vi.fn(), onClearHost: vi.fn() };
let paths: string[];
const saved = () => JSON.parse(localStorage.getItem(RECENT_SEARCHES_KEY) ?? '[]');

beforeEach(() => {
  vi.clearAllMocks();
  paths = [];
  vi.stubGlobal('fetch', async (path: string) => {
    paths.push(decodeURIComponent(path));
    const data = path.startsWith('/api/program-hosts')
      ? { items: [{ id: 7, activityName: '도자기공방' }] }
      : {
          items: Array.from({ length: 6 }, (_, id) => ({ id, title: `도자기 ${id}`, regionName: '중구' })),
          nextCursor: null,
          totalElements: 12,
        };
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
  localStorage.setItem(RECENT_SEARCHES_KEY, '["목공","도자기"]');
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  vi.useRealTimers();
  cleanup();
  localStorage.clear();
});

function open(props: Partial<React.ComponentProps<typeof SearchBox>> = {}) {
  renderInArea('customer', <SearchBox keyword="" onSearch={onSearch} onHost={onHost} {...props} />);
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

const type = (input: HTMLElement, value: string) => fireEvent.change(input, { target: { value } });

it('목록이 없는 화면은 입력을 멈추면 맞는 호스트와 프로그램 5개를 보이고, 최근 검색어에는 남기지 않는다', async () => {
  const input = open();
  type(input, '도자기');
  expect(paths).toEqual([]);
  expect(await screen.findByRole('button', { name: '검색 결과 12개 모두 보기' })).toBeTruthy();
  expect(paths.sort()).toEqual(['/api/program-hosts?keyword=도자기', '/api/programs?keyword=도자기']);
  expect(screen.getAllByRole('link')).toHaveLength(5);
  expect(screen.getAllByRole('link')[0].getAttribute('href')).toBe('/programs/0');
  expect(saved()).toEqual(['목공', '도자기']);

  fireEvent.click(screen.getByRole('button', { name: '검색 결과 12개 모두 보기' }));
  expect(onSearch).toHaveBeenCalledWith('도자기');
  expect(saved()).toEqual(['도자기', '목공']);
});

it('C-02에서는 입력을 멈추면 목록만 바꾸고, 아래에는 호스트만 보인다', async () => {
  const input = open({ list });
  type(input, ' 도자기 ');
  fireEvent.click(await screen.findByRole('button', { name: /^도자기공방/ }));
  expect(list.onType).toHaveBeenCalledExactlyOnceWith('도자기');
  expect(paths).toEqual(['/api/program-hosts?keyword=도자기']);
  expect(onHost).toHaveBeenCalledWith({ id: 7, activityName: '도자기공방' });
  expect(onSearch).not.toHaveBeenCalled();
  expect((input as HTMLInputElement).value).toBe('');
});

it('건 호스트는 칸 안에 이름표로 보이고, 누르거나 빈 칸에서 지우기 키를 누르면 해제한다', async () => {
  vi.useFakeTimers();
  const input = open({ list: { ...list, host: { id: 7, activityName: '흙과손' } } });
  expect(input.getAttribute('placeholder')).toBe('이 호스트 안에서 검색');
  type(input, '컵');
  fireEvent.keyDown(input, { key: 'Backspace' });
  expect(list.onClearHost).not.toHaveBeenCalled();
  act(() => vi.runAllTimers());
  expect(list.onType).toHaveBeenCalledWith('컵');
  // 한 호스트 안에서 찾는 동안에는 다른 호스트를 권하지 않음
  expect(paths).toEqual([]);

  type(input, '');
  fireEvent.keyDown(input, { key: 'Backspace' });
  fireEvent.click(screen.getByRole('button', { name: '호스트 흙과손 해제' }));
  expect(list.onClearHost).toHaveBeenCalledTimes(2);
});
