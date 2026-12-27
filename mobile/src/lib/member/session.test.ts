import { QueryClient, QueryObserver } from '@tanstack/react-query';
import { waitFor } from '@testing-library/react-native';
import type * as SecureStore from 'expo-secure-store';

const fetchMock = jest.fn();
const A = { accessToken: 'a1', refreshToken: 'ra' };
const B = { accessToken: 'b1', refreshToken: 'rb' };

const ok = (data: unknown) => ({ status: 200, json: async () => ({ success: true, data, error: null }) });
const unauthenticated = {
  status: 401,
  json: async () => ({
    success: false,
    data: null,
    error: { code: 'UNAUTHENTICATED', message: '', fieldErrors: null, details: null, traceId: '' },
  }),
};

type Sent = { path: string; headers: Record<string, string>; json: unknown };
const sent = (): Sent[] =>
  fetchMock.mock.calls.map(([url, init]) => ({
    path: new URL(url).pathname,
    headers: init.headers,
    json: init.body && JSON.parse(init.body),
  }));
const paths = () => sent().map(({ path }) => path);

/** 앱을 껐다 켠 것처럼 메모리는 비우고 기기에 저장한 값만 남긴다 */
function openApp() {
  let app!: typeof import('./session') & typeof import('./tokenStore') & typeof import('@/lib/api/client') &
    typeof import('@gachibook/shared');
  jest.isolateModules(() => {
    jest.doMock('expo-secure-store', () => device);
    app = {
      ...jest.requireActual('./session'),
      ...jest.requireActual('./tokenStore'),
      ...jest.requireActual('@/lib/api/client'),
      ...jest.requireActual('@gachibook/shared'),
    };
  });
  // expo를 새로 불러오면 전역 fetch를 자기 것으로 바꿈
  globalThis.fetch = fetchMock;
  return app;
}
const queryClient = new QueryClient();
let device: jest.Mocked<Pick<typeof SecureStore, 'getItemAsync' | 'setItemAsync' | 'deleteItemAsync'>>;

/** `valid`가 아닌 접근 토큰은 401. 갱신은 `refresh`가 답한다 */
function serve(valid: string, refresh: () => unknown) {
  fetchMock.mockImplementation(async (url: string, init: { headers: Record<string, string> }) => {
    if (url.endsWith('/api/auth/refresh')) {
      return refresh();
    }
    return url.includes('/api/auth/') || init.headers.Authorization === `Bearer ${valid}`
      ? ok({ name: valid })
      : unauthenticated;
  });
}

beforeEach(() => {
  const items = new Map<string, string>();
  device = {
    getItemAsync: jest.fn(async (key) => items.get(key) ?? null),
    setItemAsync: jest.fn(async (key, value) => void items.set(key, value)),
    deleteItemAsync: jest.fn(async (key) => void items.delete(key)),
  };
  fetchMock.mockReset();
  globalThis.fetch = fetchMock;
});

// 데이터를 5분 뒤 지우는 타이머가 남으면 Jest가 끝나지 않음
afterEach(() => queryClient.clear());

it('앱을 다시 켜면 저장한 토큰으로 로그인되어 있다', async () => {
  await openApp().saveLogin({ tokens: A });
  serve('a1', () => unauthenticated);
  expect(await openApp().readMember()).toEqual({ name: 'a1' });
  expect(sent()[0].headers).toMatchObject({ Authorization: 'Bearer a1', 'X-Client-Type': 'APP' });
});

it('로그인한 적이 없으면 서버에 묻지 않고 로그인 전으로 본다', async () => {
  expect(await openApp().readMember()).toBeNull();
  expect(fetchMock).not.toHaveBeenCalled();
});

it('저장한 값을 읽을 수 없으면 로그인 전으로 본다', async () => {
  device.getItemAsync.mockRejectedValue(new Error('keystore'));
  expect(await openApp().readMember()).toBeNull();
});

it('요청 여러 개가 함께 401을 받아도 갱신은 한 번만 하고 원래 요청을 다시 보낸다', async () => {
  const app = openApp();
  await app.saveLogin({ tokens: A });
  serve('a2', () => ok({ tokens: { ...A, accessToken: 'a2' } }));
  expect(await Promise.all([app.apiFetch('/api/x'), app.apiFetch('/api/y')])).toEqual([{ name: 'a2' }, { name: 'a2' }]);
  const refreshes = sent().filter(({ path }) => path === '/api/auth/refresh');
  expect(refreshes).toHaveLength(1);
  expect(refreshes[0].json).toEqual({ refreshToken: 'ra' });
  expect(refreshes[0].headers).not.toHaveProperty('Authorization');
  // 갱신한 토큰도 기기에 남음
  expect(await openApp().readTokens()).toEqual({ ...A, accessToken: 'a2' });
});

it('실시간 연결의 갱신은 로그인을 연장하지 않는다고 알리고, 로그인이 끝났으면 로그인 오류를 낸다', async () => {
  const app = openApp();
  await app.saveLogin({ tokens: A });
  serve('a2', () => ok({ tokens: { ...A, accessToken: 'a2' } }));
  await app.refreshInBackground();
  expect(sent()).toMatchObject([{ path: '/api/auth/refresh', json: { refreshToken: 'ra', background: true } }]);
  expect(await app.readTokens()).toEqual({ ...A, accessToken: 'a2' });

  serve('none', () => unauthenticated);
  const error = await app.refreshInBackground().catch((reason: unknown) => reason);
  expect(app.errorKind(error)).toBe('login');
});

it('갱신도 401이면 토큰을 지우고 로그인 전으로 본다', async () => {
  const app = openApp();
  await app.saveLogin({ tokens: A });
  serve('none', () => unauthenticated);
  expect(await app.readMember()).toBeNull();
  expect(await app.readTokens()).toBeNull();
  expect(await openApp().readTokens()).toBeNull();
});

it('갱신하다 네트워크가 끊기면 토큰을 지우지 않는다', async () => {
  const app = openApp();
  await app.saveLogin({ tokens: A });
  serve('none', () => Promise.reject(new TypeError('Network request failed')));
  const error = await app.readMember().catch((reason: unknown) => reason);
  expect(app.errorKind(error)).toBe('temporary');
  expect(await openApp().readTokens()).toEqual(A);
});

describe('답을 기다리는 동안 로그인이 바뀌면', () => {
  it('앞사람의 요청을 새로 로그인한 사람으로 다시 보내지 않는다', async () => {
    const app = openApp();
    await app.saveLogin({ tokens: A });
    fetchMock.mockImplementationOnce(async () => {
      await app.saveLogin({ tokens: B });
      return unauthenticated;
    });
    const error = await app.apiFetch('/api/me', { method: 'PUT', json: {} }).catch((reason: unknown) => reason);
    expect(app.errorKind(error)).toBe('login');
    expect(paths()).toEqual(['/api/me']);
    expect(await app.readTokens()).toEqual(B);
  });

  it('로그아웃한 뒤 늦게 온 갱신이 토큰을 되살리지 않는다', async () => {
    const app = openApp();
    await app.saveLogin({ tokens: A });
    serve('a2', async () => {
      await app.logout(queryClient);
      return ok({ tokens: { ...A, accessToken: 'a2' } });
    });
    await app.apiFetch('/api/x').catch(() => undefined);
    expect(await openApp().readTokens()).toBeNull();
  });
});

it('서버에 닿지 않아도 로그아웃하면 토큰과 불러 둔 데이터를 비운다', async () => {
  const app = openApp();
  await app.saveLogin({ tokens: A });
  queryClient.setQueryData(app.MEMBER_QUERY_KEY, { name: '김가치' });
  queryClient.setQueryData(['closed'], '앞사람');
  // 하단 탭의 다른 화면처럼 가려져 있지만 남아 있는 화면
  const queryFn = jest.fn(async () => '앞사람');
  const observer = new QueryObserver(queryClient, { queryKey: ['open'], queryFn });
  const stop = observer.subscribe(() => undefined);
  await waitFor(() => expect(observer.getCurrentResult().data).toBe('앞사람'));

  fetchMock.mockRejectedValue(new TypeError('Network request failed'));
  await app.logout(queryClient);

  expect(sent()).toMatchObject([{ path: '/api/auth/logout', json: { refreshToken: 'ra' } }]);
  expect(await openApp().readTokens()).toBeNull();
  expect(queryClient.getQueryData(app.MEMBER_QUERY_KEY)).toBeNull();
  expect(queryClient.getQueryData(['closed'])).toBeUndefined();
  expect(observer.getCurrentResult().data).toBeUndefined();
  // 가려진 화면이 바로 다시 받으면 401을 받아 로그인 화면이 열림
  expect(queryFn).toHaveBeenCalledTimes(1);
  stop();
});

it('다른 계정으로 로그인하면 이전 토큰을 바꾼다', async () => {
  const app = openApp();
  await app.saveLogin({ tokens: A });
  await app.saveLogin({ tokens: B });
  expect(await openApp().readTokens()).toEqual(B);
});
