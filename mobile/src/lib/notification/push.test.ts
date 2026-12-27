import type { NotificationBehavior } from 'expo-notifications';

const TOKENS = { accessToken: 'a1', refreshToken: 'ra' };
const TOKEN = 'ExponentPushToken[abc]';

let expoGo: boolean;
let permission: { status: string; granted: boolean };
let calls: string[];
let offline: boolean;
let handler: { handleNotification: (notification: unknown) => Promise<NotificationBehavior> } | null;
let items: Map<string, string>;
const fetchMock = jest.fn();

const notifications = {
  AndroidImportance: { HIGH: 6 },
  getPermissionsAsync: jest.fn(async () => permission),
  requestPermissionsAsync: jest.fn(async () => {
    calls.push('permission');
    return permission;
  }),
  setNotificationChannelAsync: jest.fn(async () => void calls.push('channel')),
  getExpoPushTokenAsync: jest.fn(async () => {
    calls.push('token');
    return { type: 'expo', data: TOKEN };
  }),
  setAutoServerRegistrationEnabledAsync: jest.fn(async () => undefined),
  unregisterForNotificationsAsync: jest.fn(async () => {
    if (offline) {
      throw new Error('offline');
    }
    calls.push('unregister');
  }),
  setNotificationHandler: jest.fn((next) => void (handler = next)),
};

/** 앱을 껐다 켠 것처럼 메모리는 비우고 기기에 저장한 값만 남긴다 */
function openApp() {
  let app!: typeof import('./push') & typeof import('./arrivals') & typeof import('@/lib/member/tokenStore');
  jest.isolateModules(() => {
    jest.doMock('expo', () => ({ isRunningInExpoGo: () => expoGo }));
    jest.doMock('expo-notifications', () => {
      if (expoGo) {
        throw new Error('Expo Go에서는 불러오면 안 됨');
      }
      return notifications;
    });
    jest.doMock('@/lib/config', () => ({
      config: { apiUrl: 'http://localhost:8080', webUrl: 'http://localhost:3000', expoProjectId: 'project' },
    }));
    jest.doMock('@react-native-async-storage/async-storage', () => ({
      getItem: async (key: string) => items.get(key) ?? null,
      setItem: async (key: string, value: string) => void items.set(key, value),
      removeItem: async (key: string) => void items.delete(key),
    }));
    app = {
      ...jest.requireActual('./push'),
      ...jest.requireActual('./arrivals'),
      ...jest.requireActual('@/lib/member/tokenStore'),
    };
  });
  return app;
}

const registered = () =>
  fetchMock.mock.calls
    .filter(([url]) => url.endsWith('/api/notification-devices/app'))
    .map(([, init]) => ({ method: init.method, json: JSON.parse(init.body), login: init.headers.Authorization }));

beforeEach(() => {
  jest.useFakeTimers();
  jest.spyOn(console, 'warn').mockImplementation(() => undefined);
  jest.clearAllMocks();
  expoGo = false;
  permission = { status: 'granted', granted: true };
  calls = [];
  offline = false;
  handler = null;
  items = new Map();
  fetchMock.mockReset();
  fetchMock.mockImplementation(async () => ({
    status: 200,
    json: async () => ({ success: true, data: null, error: null }),
  }));
  globalThis.fetch = fetchMock;
});

afterEach(() => {
  jest.clearAllTimers();
  jest.useRealTimers();
});

it('Expo Go에서는 푸시 코드를 불러오지 않는다', async () => {
  expoGo = true;
  const app = openApp();
  await app.saveTokens(TOKENS);
  await app.syncPush();
  await app.releasePush();
  app.handlePushWhileOpen(jest.fn());
  expect(calls).toEqual([]);
  expect(registered()).toEqual([]);
});

describe('등록', () => {
  it('로그인 전이면 묻지도 등록하지도 않는다', async () => {
    const app = openApp();
    await app.clearTokens();
    await app.syncPush();
    expect(calls).toEqual([]);
  });

  it('로그인했으면 이 로그인에 한 번만 등록한다', async () => {
    const app = openApp();
    await app.saveTokens(TOKENS);
    await app.syncPush();
    await app.syncPush();
    expect(registered()).toEqual([{ method: 'PUT', json: { token: TOKEN }, login: 'Bearer a1' }]);
  });

  it('채널을 먼저 만들고 권한을 묻는다. 거절하면 다시 켜도 묻지 않는다', async () => {
    permission = { status: 'undetermined', granted: false };
    const app = openApp();
    await app.saveTokens(TOKENS);
    await app.syncPush();
    expect(calls).toEqual(['channel', 'permission']);

    const reopened = openApp();
    await reopened.saveTokens(TOKENS);
    await reopened.syncPush();
    expect(notifications.requestPermissionsAsync).toHaveBeenCalledTimes(1);
    expect(registered()).toEqual([]);
  });

  it('등록하지 못하면 잠시 뒤 다시 한다', async () => {
    const app = openApp();
    await app.saveTokens(TOKENS);
    fetchMock.mockRejectedValueOnce(new TypeError('Network request failed'));
    await app.syncPush();
    expect(registered()).toHaveLength(1);
    await jest.advanceTimersByTimeAsync(30_000);
    expect(registered()).toHaveLength(2);
  });
});

describe('해제', () => {
  it('서버에 묻지 않고 기기의 등록을 해제한다', async () => {
    const app = openApp();
    await app.saveTokens(TOKENS);
    await app.syncPush();
    await app.clearTokens();
    fetchMock.mockClear();
    await app.releasePush();
    expect(calls.at(-1)).toBe('unregister');
    expect(notifications.setAutoServerRegistrationEnabledAsync).toHaveBeenCalledWith(false);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('해제하지 못하면 연결될 때까지 다시 한다', async () => {
    offline = true;
    const app = openApp();
    await app.clearTokens();
    await app.releasePush();
    expect(calls).toEqual([]);
    offline = false;
    await jest.advanceTimersByTimeAsync(30_000);
    expect(calls).toEqual(['unregister']);
  });

  it('해제하지 못하고 앱을 끄면 다음에 켤 때 이어서 하고, 되풀이하지 않는다', async () => {
    offline = true;
    const app = openApp();
    await app.clearTokens();
    await app.releasePush();
    jest.clearAllTimers();

    offline = false;
    const reopened = openApp();
    await reopened.syncPush();
    await reopened.syncPush();
    expect(calls).toEqual(['unregister']);
  });

  it('앞사람의 등록을 해제한 뒤에 새로 로그인한 사람을 등록한다', async () => {
    offline = true;
    const app = openApp();
    await app.clearTokens();
    await app.releasePush();
    await app.saveTokens({ accessToken: 'b1', refreshToken: 'rb' });
    offline = false;
    await app.syncPush();
    expect(calls).toEqual(['unregister', 'channel', 'token']);
    expect(registered()).toEqual([{ method: 'PUT', json: { token: TOKEN }, login: 'Bearer b1' }]);
  });
});

describe('앱을 보는 중에 온 푸시', () => {
  const arrive = (data: unknown) =>
    handler!.handleNotification({ request: { content: { title: '가치북', body: '예약이 확정됐어요.', data } } });
  const HIDDEN = { shouldShowBanner: false, shouldShowList: false };

  it('손님 알림은 앱 안의 안내로 보이고 시스템 알림은 띄우지 않는다', async () => {
    const app = openApp();
    await app.saveTokens(TOKENS);
    const onArrive = jest.fn();
    app.handlePushWhileOpen(onArrive);
    expect(await arrive({ notificationId: 5, path: '/bookings/77' })).toMatchObject(HIDDEN);
    expect(onArrive).toHaveBeenCalledWith({ id: 5, path: '/bookings/77', message: '예약이 확정됐어요.' });
  });

  it('실시간 전달로 이미 보인 알림은 넘어간다', async () => {
    const app = openApp();
    await app.saveTokens(TOKENS);
    const onArrive = jest.fn();
    app.handlePushWhileOpen(onArrive);
    expect(app.isFirstArrival(5)).toBe(true);
    expect(await arrive({ notificationId: 5, path: '/bookings/77' })).toMatchObject(HIDDEN);
    expect(onArrive).not.toHaveBeenCalled();
  });

  it('호스트 알림은 시스템 알림으로 띄운다', async () => {
    const app = openApp();
    await app.saveTokens(TOKENS);
    const onArrive = jest.fn();
    app.handlePushWhileOpen(onArrive);
    expect(await arrive({ notificationId: 6, path: '/host/bookings/77' })).toMatchObject({ shouldShowBanner: true });
    expect(onArrive).not.toHaveBeenCalled();
  });

  it('로그아웃한 뒤에 온 푸시는 보이지 않는다', async () => {
    const app = openApp();
    await app.clearTokens();
    const onArrive = jest.fn();
    app.handlePushWhileOpen(onArrive);
    expect(await arrive({ notificationId: 7, path: '/host/bookings/77' })).toMatchObject(HIDDEN);
    expect(onArrive).not.toHaveBeenCalled();
  });
});
