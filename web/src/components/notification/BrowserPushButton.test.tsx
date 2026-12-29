import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { forgetBrowserPush, syncBrowserPush } from '@/lib/notification/browserPush';
import { renderInArea } from '@/lib/testing';

import { BrowserPushButton } from './BrowserPushButton';
import { BrowserPushSwitch } from './BrowserPushSwitch';

const ORIGIN = window.location.origin;
const KEY = 'BNcRdreALRFXTkOOUHK1EtK2wtaz5Ry4YfYCA_0QTpQtUbVlUls0VJXg7A8u-Ts1XbjhazAkj7I99e8QcYP7DkM';

type Sent = { method: string; path: string; body: unknown };
let sent: Sent[];
let publicKey: string | null;
let memberId: number;
let registrations: ReturnType<typeof registration>[];
const requestPermission = vi.fn<() => Promise<NotificationPermission>>();

/** 구독 하나를 가질 수 있는 서비스 워커 등록 */
function registration(scope: string, subscribed = false) {
  const subscription = {
    toJSON: () => ({ endpoint: `https://fcm.googleapis.com${scope}`, keys: { p256dh: 'p', auth: 'a' } }),
    unsubscribe: vi.fn(async () => {
      current = null;
      return true;
    }),
  };
  let current: typeof subscription | null = subscribed ? subscription : null;
  return {
    scope: ORIGIN + scope,
    active: { state: 'activated' },
    subscription,
    pushManager: {
      getSubscription: async () => current,
      subscribe: vi.fn(async () => (current = subscription)),
    },
  };
}

function setPermission(permission: NotificationPermission) {
  vi.stubGlobal('Notification', { permission, requestPermission });
}

beforeEach(() => {
  sent = [];
  publicKey = KEY;
  memberId = 1;
  registrations = [];
  localStorage.clear();
  requestPermission.mockReset().mockImplementation(async () => {
    setPermission('granted');
    return 'granted';
  });
  setPermission('default');
  vi.stubGlobal('isSecureContext', true);
  vi.stubGlobal('PushManager', class {});
  Object.defineProperty(navigator, 'serviceWorker', {
    configurable: true,
    value: {
      getRegistrations: async () => registrations,
      register: vi.fn(async (_url: string, { scope }: { scope: string }) => {
        const found = registrations.find((each) => each.scope === ORIGIN + scope);
        if (found) {
          return found;
        }
        const made = registration(scope);
        registrations.push(made);
        return made;
      }),
    },
  });
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    sent.push({ method: init.method ?? 'GET', path, body: init.body ? JSON.parse(String(init.body)) : undefined });
    const data = path === '/api/me' ? { id: memberId } : path === '/api/web-push/public-key' ? { publicKey } : null;
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  Reflect.deleteProperty(navigator, 'serviceWorker');
});

const button = () => screen.findByRole('button', { name: '브라우저 알림 켜기' });
const puts = () => sent.filter(({ method }) => method === 'PUT').map(({ path }) => path);
/** 켜진 것으로 만든다 */
function turnedOn(scope: string, area: 'customer' | 'host', member: number) {
  setPermission('granted');
  const made = registration(scope, true);
  registrations.push(made);
  localStorage.setItem(`gachibook.browserPush.${area}`, String(member));
  return made;
}

it('지원하지 않는 브라우저에는 아무것도 보이지 않고 서버에도 묻지 않는다', async () => {
  Reflect.deleteProperty(navigator, 'serviceWorker');
  const { container } = renderInArea('customer', <BrowserPushButton showWhenOn />);
  await new Promise((resolve) => setTimeout(resolve, 20));
  expect(container.querySelector('button, p')).toBeNull();
  expect(sent).toEqual([]);
});

it('공개 키가 없는 환경에는 아무것도 보이지 않는다', async () => {
  publicKey = null;
  const { container } = renderInArea('customer', <BrowserPushButton showWhenOn />);
  await waitFor(() => expect(sent.map(({ path }) => path)).toContain('/api/web-push/public-key'));
  await new Promise((resolve) => setTimeout(resolve, 20));
  expect(container.querySelector('button, p')).toBeNull();
});

it('누를 때만 허용을 묻고, 켜면 그 영역에 등록한 뒤 사라진다', async () => {
  renderInArea('host', <BrowserPushButton />);
  const turnOn = await button();
  expect(requestPermission).not.toHaveBeenCalled();
  expect(registrations).toEqual([]);

  fireEvent.click(turnOn);
  await screen.findByText(/다시 로그인할 때까지/);
  expect(requestPermission).toHaveBeenCalledTimes(1);
  expect(registrations.map(({ scope }) => scope)).toEqual([`${ORIGIN}/host`]);
  expect(sent.find(({ method }) => method === 'PUT')).toEqual({
    method: 'PUT',
    path: '/api/host/notification-devices/browser',
    body: { endpoint: 'https://fcm.googleapis.com/host', p256dh: 'p', auth: 'a' },
  });
  await waitFor(() => expect(screen.queryByRole('button', { name: '브라우저 알림 켜기' })).toBeNull());
});

it('차단했으면 누를 때 브라우저 설정에서 허용하도록 안내한다', async () => {
  setPermission('denied');
  requestPermission.mockResolvedValue('denied');
  renderInArea('customer', <BrowserPushButton />);
  fireEvent.click(await button());
  await screen.findByText(/브라우저 설정에서/);
  expect(puts()).toEqual([]);
});

it('설정 화면에는 켜져 있다는 글과 끄는 방법을 보인다', async () => {
  turnedOn('/', 'customer', 1);
  renderInArea('customer', <BrowserPushButton showWhenOn />);
  await screen.findByText(/끄려면 브라우저 설정/);
  expect(screen.queryByRole('button', { name: '브라우저 알림 켜기' })).toBeNull();
});

it('호스트 센터의 스위치는 켜고 끄며, 끄면 이 영역의 구독만 없앤다', async () => {
  const customer = turnedOn('/', 'customer', 1);
  const host = turnedOn('/host', 'host', 1);
  renderInArea('host', <BrowserPushSwitch />);
  const toggle = await screen.findByRole('switch', { name: '브라우저 알림' });
  expect(toggle.getAttribute('aria-checked')).toBe('true');
  fireEvent.click(toggle);
  await waitFor(() => expect(toggle.getAttribute('aria-checked')).toBe('false'));
  expect(host.subscription.unsubscribe).toHaveBeenCalled();
  expect(customer.subscription.unsubscribe).not.toHaveBeenCalled();
  fireEvent.click(toggle);
  await waitFor(() => expect(toggle.getAttribute('aria-checked')).toBe('true'));
  expect(puts()).toEqual(['/api/host/notification-devices/browser']);
});

it('스위치는 알림을 허용하지 않으면 꺼진 채로 둔다', async () => {
  requestPermission.mockResolvedValue('denied');
  renderInArea('host', <BrowserPushSwitch />);
  const toggle = await screen.findByRole('switch', { name: '브라우저 알림' });
  fireEvent.click(toggle);
  await screen.findByText(/브라우저 설정에서/);
  expect(toggle.getAttribute('aria-checked')).toBe('false');
});

it('다른 영역의 등록만 있으면 꺼진 것으로 본다', async () => {
  turnedOn('/', 'customer', 1);
  renderInArea('host', <BrowserPushButton />);
  await button();
});

it('다른 회원이 켠 브라우저는 꺼진 것으로 본다', async () => {
  turnedOn('/', 'customer', 2);
  renderInArea('customer', <BrowserPushButton />);
  await button();
});

it('같은 회원이 다시 로그인하면 묻지 않고 그 영역만 등록한다', async () => {
  turnedOn('/', 'customer', 1);
  turnedOn('/host', 'host', 1);
  await syncBrowserPush('customer', async () => 1);
  expect(puts()).toEqual(['/api/notification-devices/browser']);
  expect(requestPermission).not.toHaveBeenCalled();
});

it('다른 회원이 로그인하면 두 영역의 구독을 모두 없앤다', async () => {
  const customer = turnedOn('/', 'customer', 1);
  const host = turnedOn('/host', 'host', 1);
  await syncBrowserPush('customer', async () => 2);
  expect(customer.subscription.unsubscribe).toHaveBeenCalled();
  expect(host.subscription.unsubscribe).toHaveBeenCalled();
  expect(localStorage).toHaveLength(0);
  expect(puts()).toEqual([]);
});

it('켠 적이 없으면 회원도 읽지 않는다', async () => {
  const readMemberId = vi.fn(async () => 1);
  await syncBrowserPush('customer', readMemberId);
  expect(readMemberId).not.toHaveBeenCalled();
});

it('로그아웃하면 구독과 켠 회원 번호를 없앤다', async () => {
  const customer = turnedOn('/', 'customer', 1);
  await forgetBrowserPush();
  expect(customer.subscription.unsubscribe).toHaveBeenCalled();
  expect(localStorage).toHaveLength(0);
});
