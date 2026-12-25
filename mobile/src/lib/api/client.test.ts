import { errorKind } from '@gachibook/shared';

import { clearTokens, saveTokens } from '@/lib/member/tokenStore';

import { apiFetch } from './client';

const fetchMock = jest.fn();
const ok = { status: 200, json: async () => ({ success: true, data: 1, error: null }) };

beforeEach(async () => {
  fetchMock.mockReset();
  globalThis.fetch = fetchMock;
  await clearTokens();
});

it('서버 주소로 부르고 쿠키를 보내지 않는다', async () => {
  fetchMock.mockResolvedValue(ok);
  expect(await apiFetch('/api/items', { method: 'POST', json: { a: 1 } })).toBe(1);
  const [url, init] = fetchMock.mock.calls[0];
  expect(url).toMatch(/^http.*\/api\/items$/);
  expect(init).toMatchObject({ credentials: 'omit', body: '{"a":1}' });
  expect(init.headers).not.toHaveProperty('Authorization');
});

it('로그인 토큰이 있으면 Authorization 헤더로 보낸다', async () => {
  await saveTokens({ accessToken: 'token', refreshToken: 'refresh' });
  fetchMock.mockResolvedValue(ok);
  await apiFetch('/api/items');
  expect(fetchMock.mock.calls[0][1].headers.Authorization).toBe('Bearer token');
});

describe('응답이 없을 때', () => {
  beforeEach(() => {
    jest.useFakeTimers();
    fetchMock.mockImplementation(
      (_, { signal }: { signal: AbortSignal }) =>
        new Promise((_resolve, reject) => signal.addEventListener('abort', () => reject(new Error('aborted')))),
    );
  });
  afterEach(() => jest.useRealTimers());

  it('조회는 30초 뒤 일시 오류로 끝난다', async () => {
    const result = apiFetch('/api/items').catch((error: unknown) => errorKind(error));
    await jest.advanceTimersByTimeAsync(30_000);
    expect(await result).toBe('temporary');
  });

  it('저장은 끊지 않는다', async () => {
    const settled = jest.fn();
    void apiFetch('/api/items', { method: 'POST' }).then(settled, settled);
    await jest.advanceTimersByTimeAsync(120_000);
    expect(settled).not.toHaveBeenCalled();
  });
});
