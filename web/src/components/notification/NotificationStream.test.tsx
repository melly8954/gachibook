import { act, cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea } from '@/lib/testing';

import { NotificationBell } from './NotificationBell';
import { NotificationStream } from './NotificationStream';

const push = vi.fn();
vi.mock('next/navigation', () => ({ usePathname: () => '/', useRouter: () => ({ push }) }));

const encoder = new TextEncoder();
const ARRIVED = {
  id: 7,
  kind: 'BOOKING_CONFIRMED',
  message: '도자기 예약이 확정됐어요.',
  detail: null,
  targetPath: '/bookings/3',
  read: false,
  createdAt: '2026-12-27T01:00:00Z',
  count: 3,
};
let streams: { send: (name: string, data: unknown) => void; signal: AbortSignal }[];
let sent: string[];
let loggedIn: boolean;

const setVisible = (visible: boolean) => {
  Object.defineProperty(document, 'visibilityState', { configurable: true, value: visible ? 'visible' : 'hidden' });
  document.dispatchEvent(new Event('visibilitychange'));
};

beforeEach(() => {
  streams = [];
  sent = [];
  loggedIn = true;
  push.mockReset();
  window.history.replaceState(null, '', '/');
  setVisible(true);
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    if (path.endsWith('/stream')) {
      const body = new ReadableStream<Uint8Array>({
        start: (controller) =>
          void streams.push({
            signal: init.signal!,
            send: (name, data) => controller.enqueue(encoder.encode(`event:${name}\ndata:${JSON.stringify(data)}\n\n`)),
          }),
      });
      return new Response(body);
    }
    sent.push(`${init.method ?? 'GET'} ${path}`);
    if (!loggedIn) {
      return new Response(null, { status: 401 });
    }
    const data = path === '/api/me' ? { id: 1 } : { count: path.endsWith('/read') ? 2 : 1 };
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const open = async () => {
  const view = renderInArea(
    'customer',
    <>
      <NotificationBell />
      <NotificationStream memberId={1} />
    </>,
  );
  await waitFor(() => expect(streams).toHaveLength(1));
  await screen.findByRole('link', { name: /^알림함, 안 읽은 알림/ });
  return view;
};

it('새 알림이 오면 안내와 숫자를 보이고, 누르면 읽음으로 바꾸고 이동한다', async () => {
  await open();
  act(() => streams[0].send('notification', ARRIVED));
  const link = await screen.findByRole('link', { name: ARRIVED.message });
  await screen.findByRole('link', { name: '알림함, 안 읽은 알림 3개' });
  // 이탈 경고를 거쳐 가거나 새 탭으로 열어도 읽음으로 바뀌게 번호를 담음
  expect(link.getAttribute('href')).toBe('/bookings/3#notification=7');

  fireEvent.click(link);
  expect(push).toHaveBeenCalledExactlyOnceWith('/bookings/3');
  await screen.findByRole('link', { name: '알림함, 안 읽은 알림 2개' });
  expect(sent).toContain('POST /api/notifications/7/read');
  expect(screen.queryByRole('link', { name: ARRIVED.message })).toBeNull();
});

it('이탈 경고가 막은 누르기는 읽음으로 바꾸지 않는다', async () => {
  await open();
  act(() => streams[0].send('notification', ARRIVED));
  const link = await screen.findByRole('link', { name: ARRIVED.message });
  const guard = (event: Event) => {
    event.preventDefault();
    event.stopPropagation();
  };
  document.addEventListener('click', guard, { capture: true });
  fireEvent.click(link);
  document.removeEventListener('click', guard, { capture: true });
  expect(push).not.toHaveBeenCalled();
  expect(sent.some((each) => each.startsWith('POST'))).toBe(false);
});

it('주소의 알림 번호를 읽음으로 바꾸고 주소에서 지운다', async () => {
  window.history.replaceState(null, '', '/?a=1#notification=9');
  await open();
  await waitFor(() => expect(sent).toContain('POST /api/notifications/9/read'));
  expect(window.location.hash).toBe('');
  expect(window.location.search).toBe('?a=1');
});

it('탭이 가려지면 끊고 다시 보이면 연결한다', async () => {
  await open();
  setVisible(false);
  expect(streams[0].signal.aborted).toBe(true);
  setVisible(true);
  await waitFor(() => expect(streams).toHaveLength(2));
});

it('closed 뒤에는 로그인이 확인될 때까지 연결하지 않는다', async () => {
  await open();
  act(() => streams[0].send('closed', ''));
  loggedIn = false;
  await waitFor(() => expect(streams[0].signal.aborted).toBe(true));
  sent = [];
  window.dispatchEvent(new Event('focus'));
  await waitFor(() => expect(sent).toContain('GET /api/me'));
  await new Promise((resolve) => setTimeout(resolve, 20));
  expect(streams).toHaveLength(1);

  loggedIn = true;
  window.dispatchEvent(new Event('focus'));
  await waitFor(() => expect(streams).toHaveLength(2));
});

it('화면이 사라지면 바로 끊는다', async () => {
  const { unmount } = await open();
  unmount();
  expect(streams[0].signal.aborted).toBe(true);
});
