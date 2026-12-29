import type { components } from '@gachibook/api-types';
import { Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';
import { AppState, Linking } from 'react-native';

import NotificationsScreen from '@/app/notifications';
import SettingsScreen from '@/app/settings';
import { ToastProvider } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { ApiProvider } from '@/lib/api/ApiProvider';
import { clearTokens, saveTokens } from '@/lib/member/tokenStore';

import { Notifications } from './NotificationStream';

const mockStream = jest.fn();
jest.mock('expo/fetch', () => ({ fetch: (...args: unknown[]) => mockStream(...args) }));

type Item = components['schemas']['NotificationItem'];
const CONFIRMED: Item = {
  id: 9,
  kind: 'BOOKING_CONFIRMED',
  message: '핸드드립 커피 입문 예약이 확정됐어요.',
  detail: null,
  targetPath: '/bookings/77',
  read: false,
  createdAt: '2026-12-27T10:12:00+09:00',
};
const REJECTED: Item = {
  ...CONFIRMED,
  id: 4,
  kind: 'HOST_APPLICATION_REJECTED',
  message: '호스트 입점 신청이 반려됐어요.',
  detail: '서류가 흐려요',
  targetPath: '/me/host-application',
  read: true,
};

const ok = (data: unknown) => ({ status: 200, json: async () => ({ success: true, data, error: null }) });
let items: Item[];
let count: number;
let sent: { api: string; json: unknown }[];
/** 연 스트림에 이벤트를 보낸다 */
let push: (name: string, data: unknown) => void;
let signal: AbortSignal;

beforeEach(async () => {
  items = [CONFIRMED, REJECTED];
  count = 1;
  sent = [];
  jest.mocked(AppState.addEventListener).mockClear();
  mockStream.mockReset();
  mockStream.mockImplementation(async (_url: string, init: { signal: AbortSignal }) => {
    signal = init.signal;
    const body = new ReadableStream<Uint8Array>({
      start(controller) {
        push = (name, data) =>
          controller.enqueue(new TextEncoder().encode(`event: ${name}\ndata: ${JSON.stringify(data)}\n\n`));
        push('connected', { count });
      },
    });
    return { status: 200, ok: true, body };
  });
  globalThis.fetch = jest.fn(async (input: string, { method, body }: { method: string; body?: string }) => {
    const { pathname, searchParams } = new URL(input);
    if (method !== 'GET') {
      const json = JSON.parse(body ?? 'null');
      sent.push({ api: `${method} ${pathname}`, json });
      count = 0;
      return ok(method === 'PUT' ? json : { count });
    }
    switch (pathname) {
      case '/api/me':
        return ok({ id: 1, email: 'a@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 });
      case '/api/notifications/unread-count':
        return ok({ count });
      case '/api/me/notification-settings':
        return ok({ sessionReminderPush: true });
      default:
        if (searchParams.get('unread') === 'true') {
          const unread = items.filter(({ read }) => !read);
          return ok({ items: unread, nextCursor: null, totalElements: unread.length });
        }
        return ok({ items, nextCursor: null, totalElements: items.length });
    }
  }) as unknown as typeof fetch;
  await saveTokens({ accessToken: 'access', refreshToken: 'refresh' });
});

const open = (initialUrl: string) =>
  renderRouter(
    {
      _layout: () => (
        <ToastProvider>
          <ApiProvider>
            <Stack screenOptions={{ headerShown: false }} />
            <Notifications />
          </ApiProvider>
        </ToastProvider>
      ),
      index: () => <Screen tab title="홈" />,
      login: () => null,
      programs: () => null,
      notifications: NotificationsScreen,
      settings: SettingsScreen,
      'bookings/[id]': () => null,
    },
    { initialUrl },
  );

describe('C-16 알림함', () => {
  it('아이콘에 안 읽은 수를 보이고, 누르면 알림함이 열린다', async () => {
    const app = await open('/');
    await fireEvent.press(await screen.findByRole('button', { name: '알림함, 안 읽은 알림 1개' }));
    await waitFor(() => expect(app.getPathname()).toBe('/notifications'));
    expect(await screen.findByText(`${items.length}건 · 최신순`)).toBeTruthy();
    expect(screen.getByText('90일이 지난 알림은 사라져요.')).toBeTruthy();
  });

  it('누르면 읽음으로 바꾸면서 창을 열고, 자세히 보기로 앱 화면을 연다', async () => {
    const app = await open('/notifications');
    await fireEvent.press(await screen.findByRole('button', { name: /안 읽음, 핸드드립/ }));
    expect(await screen.findByRole('header', { name: CONFIRMED.message })).toBeTruthy();
    expect(app.getPathname()).toBe('/notifications');
    await fireEvent.press(screen.getByRole('button', { name: '자세히 보기' }));
    await waitFor(() => expect(app.getPathname()).toBe('/bookings/77'));
    expect(sent).toEqual([{ api: 'POST /api/notifications/9/read', json: null }]);
  });

  it('앱에 없는 화면은 웹 브라우저로 연다', async () => {
    const openURL = jest.spyOn(Linking, 'openURL').mockResolvedValue();
    const app = await open('/notifications');
    await fireEvent.press(await screen.findByRole('button', { name: /반려됐어요., 서류가 흐려요/ }));
    await fireEvent.press(await screen.findByRole('button', { name: '자세히 보기' }));
    expect(openURL).toHaveBeenCalledWith('http://localhost:3000/me/host-application#notification=4');
    expect(app.getPathname()).toBe('/notifications');
  });

  it('목록은 한 줄로 이어 보이고, 창은 줄바꿈까지 전체 글을 보이며 바깥을 누르면 닫힌다', async () => {
    items = [{ ...REJECTED, detail: '서류가 흐려요.\n\n다시 올려 주세요.' }];
    await open('/notifications');
    expect((await screen.findByText('서류가 흐려요. 다시 올려 주세요.')).props.numberOfLines).toBe(1);
    await fireEvent.press(screen.getByRole('button', { name: /반려됐어요/ }));
    await screen.findByRole('button', { name: '자세히 보기' });
    const shown = screen.getAllByText(/서류가 흐려요/).map(({ props }) => props.children);
    expect(shown).toContain(items[0]!.detail);
    await fireEvent.press(screen.getByTestId('dialog-outside', { includeHiddenElements: true }));
    expect(screen.queryByRole('button', { name: '자세히 보기' })).toBeNull();
    expect(sent).toEqual([]);
  });

  it('안 읽음 탭은 안 읽은 알림만 보인다', async () => {
    await open('/notifications');
    expect(await screen.findByText(REJECTED.message)).toBeTruthy();
    await fireEvent.press(screen.getByRole('tab', { name: '안 읽음' }));
    expect(await screen.findByText('1건 · 최신순')).toBeTruthy();
    expect(screen.getByText(CONFIRMED.message)).toBeTruthy();
    expect(screen.queryByText(REJECTED.message)).toBeNull();
  });

  it('화면이 받은 가장 최근 알림까지 모두 읽음으로 바꾼다', async () => {
    await open('/notifications');
    await waitFor(() => expect(screen.getByRole('button', { name: '모두 읽음' })).toBeEnabled());
    await fireEvent.press(screen.getByRole('button', { name: '모두 읽음' }));
    await waitFor(() => expect(screen.getByRole('button', { name: '모두 읽음' })).toBeDisabled());
    expect(sent).toEqual([{ api: 'POST /api/notifications/read-all', json: { lastId: 9 } }]);
    expect(screen.getByRole('button', { name: '모두 읽음' })).toBeDisabled();
  });

  it('비어 있으면 이유와 함께 프로그램 둘러보기를 둔다', async () => {
    items = [];
    count = 0;
    const app = await open('/notifications');
    expect(await screen.findByText('아직 받은 알림이 없어요.')).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: '프로그램 둘러보기' }));
    await waitFor(() => expect(app.getPathname()).toBe('/programs'));
  });

  it('로그인 전이면 숫자 없이 보이고, 누르면 로그인 화면을 거친다', async () => {
    await clearTokens();
    const app = await open('/');
    await fireEvent.press(await screen.findByRole('button', { name: '알림함' }));
    await waitFor(() => expect(app.getPathname()).toBe('/login'));
    expect(app.getSearchParams()).toEqual({ next: '/notifications' });
    expect(mockStream).not.toHaveBeenCalled();
  });
});

describe('실시간 전달', () => {
  it('새 알림을 짧게 안내하고 숫자를 바꾼다. 누르면 그 화면이 열린다', async () => {
    const app = await open('/');
    await screen.findByRole('button', { name: '알림함, 안 읽은 알림 1개' });
    expect(mockStream.mock.calls[0][0]).toBe('http://localhost:8080/api/notifications/stream');
    expect(mockStream.mock.calls[0][1].headers).toMatchObject({ Authorization: 'Bearer access' });

    await act(async () => push('notification', { ...CONFIRMED, id: 10, count: 2 }));
    expect(await screen.findByRole('button', { name: '알림함, 안 읽은 알림 2개' })).toBeTruthy();
    await fireEvent.press(await screen.findByRole('link', { name: CONFIRMED.message }));
    await waitFor(() => expect(app.getPathname()).toBe('/bookings/77'));
    expect(sent).toEqual([{ api: 'POST /api/notifications/10/read', json: null }]);
    expect(screen.queryByRole('link', { name: CONFIRMED.message })).toBeNull();
  });

  it('앱이 뒤로 가면 끊고, 돌아오면 다시 잇는다', async () => {
    await open('/');
    await screen.findByRole('button', { name: '알림함, 안 읽은 알림 1개' });
    const change = async (state: 'background' | 'active') =>
      act(async () =>
        jest.mocked(AppState.addEventListener).mock.calls.forEach(([, listener]) => listener(state)),
      );
    await change('background');
    expect(signal.aborted).toBe(true);
    count = 5;
    await change('active');
    expect(await screen.findByRole('button', { name: '알림함, 안 읽은 알림 5개' })).toBeTruthy();
    expect(mockStream).toHaveBeenCalledTimes(2);
  });
});

describe('C-17 설정', () => {
  it('회차 전날 안내 푸시를 끄면 바로 저장한다', async () => {
    await open('/settings');
    const name = '회차 전날 안내 푸시';
    expect(await screen.findByRole('switch', { name, checked: true })).toBeTruthy();
    await fireEvent.press(screen.getByRole('switch', { name }));
    expect(await screen.findByRole('switch', { name, checked: false })).toBeTruthy();
    expect(sent).toEqual([{ api: 'PUT /api/me/notification-settings', json: { sessionReminderPush: false } }]);
  });

  it('로그인 전이면 알림 설정을 두지 않는다', async () => {
    await clearTokens();
    await open('/settings');
    expect(await screen.findByText('화면 모드')).toBeTruthy();
    expect(screen.queryByText('알림')).toBeNull();
  });
});
