import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter } from '@/lib/testing';

import Page from './page';

type Item = components['schemas']['HostNoticeItem'];

// 실제 useSearchParams처럼 pushState와 replaceState로 바꾼 주소를 따라감
vi.mock('next/navigation', async () => {
  const { useSyncExternalStore } = await import('react');
  const subscribe = (onChange: () => void) => {
    window.addEventListener('test-url', onChange);
    return () => window.removeEventListener('test-url', onChange);
  };
  return {
    useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
    usePathname: () => '/host/notices',
    useSearchParams: () => new URLSearchParams(useSyncExternalStore(subscribe, () => window.location.search)),
  };
});
const { pushState, replaceState } = window.history;

const item = (id: number, changes: Partial<Item> = {}): Item => ({
  id,
  title: `공지 ${id}`,
  audience: 'ALL',
  pinned: false,
  publishedAt: '2026-12-18T00:00:00Z',
  ...changes,
});

let items: Item[];
let calls: URL[];

beforeEach(() => {
  items = [item(1, { audience: 'HOST', pinned: true }), item(2)];
  calls = [];
  Element.prototype.scrollIntoView = vi.fn();
  vi.stubGlobal('fetch', async (path: string) => {
    const url = new URL(path, 'http://localhost');
    calls.push(url);
    const id = Number(url.pathname.split('/')[4]);
    if (id === 404) {
      const error = { code: 'NOT_FOUND', message: '', fieldErrors: null, details: null, traceId: '' };
      return new Response(JSON.stringify({ success: false, data: null, error }), { status: 404 });
    }
    const data = id
      ? { ...item(id), body: `본문 ${id}`, images: [] }
      : { items, page: Number(url.searchParams.get('page')), size: 10, totalElements: 12, totalPages: 2 };
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
  for (const [name, original] of Object.entries({ pushState, replaceState })) {
    window.history[name as 'pushState'] = (...args) => {
      original.apply(window.history, args);
      window.dispatchEvent(new Event('test-url'));
    };
  }
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  Object.assign(window.history, { pushState, replaceState });
});

async function open(search = '') {
  pushState.call(window.history, null, '', `/host/notices${search}`);
  renderInHostCenter(<Page />);
  await screen.findByRole('button', { name: /공지 2/ });
}
const row = (name: RegExp) => screen.getByRole('button', { name });
const details = () => calls.filter(({ pathname }) => pathname !== '/api/host/notices').map(({ pathname }) => pathname);

it('호스트 대상과 상단 고정에 표시를 단다', async () => {
  await open();
  expect(within(row(/공지 1/)).getByText('호스트 대상')).toBeTruthy();
  expect(within(row(/공지 1/)).getByText('고정')).toBeTruthy();
  expect(within(row(/공지 2/)).queryByText('호스트 대상')).toBeNull();
  expect(within(row(/공지 2/)).queryByText('고정')).toBeNull();
  expect(details()).toEqual([]);
});

it('누르면 그 자리에서 펼치며 본문을 부르고, 다시 누르면 접는다', async () => {
  await open();
  fireEvent.click(row(/공지 2/));
  expect(await screen.findByText('본문 2')).toBeTruthy();
  expect(window.location.search).toBe('?open=2');
  expect(row(/공지 2/).getAttribute('aria-expanded')).toBe('true');
  fireEvent.click(row(/공지 2/));
  await waitFor(() => expect(screen.queryByText('본문 2')).toBeNull());
  expect(window.location.search).toBe('');
});

it('주소로 연 공지가 지금 쪽에 없어도 목록 위에 펼친다', async () => {
  await open('?open=77');
  expect(await screen.findByText('본문 77')).toBeTruthy();
  const opened = row(/공지 77/);
  expect(opened.getAttribute('aria-expanded')).toBe('true');
  expect(opened.compareDocumentPosition(row(/공지 1/)) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  expect(screen.getAllByRole('button', { name: /^(고정)?공지 \d/ })).toHaveLength(3);
});

it('주소로 연 공지가 지금 쪽에 있으면 한 번만 보인다', async () => {
  await open('?open=1');
  expect(await screen.findByText('본문 1')).toBeTruthy();
  expect(screen.getAllByRole('button', { name: /공지 1/ })).toHaveLength(1);
});

it.each(['404', 'abc'])('볼 수 없는 공지(%s)면 알리고 목록은 그대로 둔다', async (id) => {
  await open(`?open=${id}`);
  expect(await screen.findByText('볼 수 없는 공지예요')).toBeTruthy();
  expect(row(/공지 1/)).toBeTruthy();
});

it('제목 검색과 쪽 번호를 주소에 담는다', async () => {
  await open('?open=2');
  fireEvent.change(screen.getByRole('textbox', { name: '제목' }), { target: { value: '연휴' } });
  fireEvent.click(screen.getByRole('button', { name: '검색' }));
  await waitFor(() => expect(calls.at(-1)?.searchParams.get('keyword')).toBe('연휴'));
  fireEvent.click(await screen.findByRole('button', { name: '2쪽' }));
  await waitFor(() => expect(calls.at(-1)?.searchParams.get('page')).toBe('2'));
  const query = new URLSearchParams(window.location.search);
  expect([query.get('keyword'), query.get('page')]).toEqual(['연휴', '2']);
});

it('공지가 없을 때와 검색 결과가 없을 때를 나누어 안내한다', async () => {
  items = [];
  pushState.call(window.history, null, '', '/host/notices');
  renderInHostCenter(<Page />);
  expect(await screen.findByText('아직 올라온 공지가 없어요.')).toBeTruthy();
  window.history.pushState(null, '', '?keyword=연휴');
  expect(await screen.findByText('제목에 맞는 공지가 없어요.')).toBeTruthy();
});
