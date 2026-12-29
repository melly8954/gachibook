import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog } from '@/lib/testing';

import Page from './page';

vi.mock('next/navigation', () => ({
  useRouter: () => ({ replace: vi.fn() }),
  usePathname: () => '/notifications',
  useSearchParams: () => new URLSearchParams(window.location.search),
}));
vi.mock('@/components/notification/BrowserPushButton', () => ({ BrowserPushButton: () => null }));

const ITEM = {
  id: 9,
  kind: 'BOOKING_REJECTED',
  message: '도자기 예약이 거절됐어요.',
  detail: '공방 사정이에요.\n\n다음에 만나요.',
  targetPath: '/bookings/77',
  read: false,
  createdAt: '2020-12-27T10:12:00+09:00',
};
let posted: string[];
let lists: string[];

beforeEach(() => {
  stubDialog();
  posted = [];
  lists = [];
  window.history.replaceState(null, '', '/notifications');
  vi.stubGlobal('scrollTo', vi.fn());
  vi.stubGlobal('fetch', async (path: string, { method = 'GET' }: RequestInit = {}) => {
    if (method === 'POST') {
      posted.push(path);
    }
    if (path.startsWith('/api/notifications?')) {
      lists.push(path);
    }
    const data = path.startsWith('/api/me')
      ? { id: 1, email: 'a@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 }
      : method === 'POST'
        ? { count: 0 }
        : { items: [{ ...ITEM, read: posted.length > 0 }], nextCursor: null, totalElements: 3 };
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it('누르면 읽음으로 바꾸면서 전체 글을 창에 보이고, 관련 화면으로 가는 링크를 둔다', async () => {
  renderInArea('customer', <Page />);
  const row = await screen.findByRole('button', { name: /안 읽음\s*도자기/ });
  expect(screen.getByText('3건 · 최신순')).toBeTruthy();
  fireEvent.click(row);
  const dialog = screen.getByRole('dialog', { name: ITEM.message });
  expect(dialog.textContent).toContain(ITEM.detail);
  expect(dialog.textContent).toContain('2020년 12월 27일 (일) 오전 10:12');
  expect(screen.getByRole('link', { name: '자세히 보기' }).getAttribute('href')).toBe('/bookings/77');
  await waitFor(() => expect(row.textContent).not.toContain('안 읽음'));

  fireEvent.click(screen.getByRole('button', { name: '닫기' }));
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
  // 이미 읽은 알림은 창만 다시 연다
  fireEvent.click(row);
  expect(screen.getByRole('dialog', { name: ITEM.message })).toBeTruthy();
  expect(posted).toEqual(['/api/notifications/9/read']);
});

it('주소의 탭에 따라 안 읽은 알림만 부르고, 전체로 돌아오면 주소에서 지운다', async () => {
  window.history.replaceState(null, '', '/notifications?tab=unread');
  renderInArea('customer', <Page />);
  await screen.findByRole('button', { name: /도자기/ });
  expect(lists).toEqual(['/api/notifications?unread=true']);
  fireEvent.click(screen.getByRole('button', { name: '전체' }));
  expect(window.location.search).toBe('');
});

it('창 바깥을 누르면 닫고, 창 안을 누르면 그대로 둔다', async () => {
  renderInArea('customer', <Page />);
  fireEvent.click(await screen.findByRole('button', { name: /도자기/ }));
  const dialog = screen.getByRole('dialog');
  dialog.getBoundingClientRect = () => ({ left: 100, right: 500, top: 100, bottom: 400 }) as DOMRect;
  const press = (clientX: number) => {
    fireEvent.mouseDown(dialog, { clientX, clientY: 200 });
    fireEvent.click(dialog, { clientX, clientY: 200 });
  };
  press(120);
  expect(screen.getByRole('link', { name: '자세히 보기' })).toBeTruthy();
  press(20);
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
});
