import { errorKind } from '@gachibook/shared';
import { QueryClient } from '@tanstack/react-query';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { LOGIN_QUERY_KEY } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';

import { forgetMember, readMember } from './session';

const REFRESH = '/api/auth/refresh';
const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });
const ok = (data: unknown) => json(200, { success: true, data, error: null });
const loggedOut = () =>
  json(401, {
    success: false,
    data: null,
    error: { code: 'UNAUTHENTICATED', message: '', fieldErrors: null, details: null, traceId: '' },
  });

let accessValid: boolean;
let refresh: () => Response;
const fetchMock = vi.fn(async (path: string) => {
  await Promise.resolve();
  if (path === REFRESH) {
    const response = refresh();
    accessValid = response.ok;
    return response;
  }
  return accessValid ? ok(path) : loggedOut();
});
const callsOf = (path: string) => fetchMock.mock.calls.filter(([called]) => called === path).length;

beforeEach(() => {
  accessValid = false;
  refresh = () => ok({ tokens: null });
  vi.stubGlobal('fetch', fetchMock);
});
afterEach(() => {
  fetchMock.mockClear();
  vi.unstubAllGlobals();
});

describe('회원의 접근 토큰 갱신', () => {
  it('401이면 회원의 갱신을 한 번 하고 원래 요청을 다시 보낸다', async () => {
    await expect(apiFetch('/api/me')).resolves.toBe('/api/me');
    expect(callsOf(REFRESH)).toBe(1);
    expect(callsOf('/api/me')).toBe(2);
    expect(callsOf('/api/admin/auth/refresh')).toBe(0);
  });

  it('여러 요청이 겹쳐 401을 받아도 갱신은 한 번만 한다', async () => {
    const paths = ['/api/me', '/api/me/withdrawal', '/api/bookings'];
    await expect(Promise.all(paths.map((path) => apiFetch(path)))).resolves.toEqual(paths);
    expect(callsOf(REFRESH)).toBe(1);
  });

  it.each(['/api/auth/login', '/api/auth/refresh'])('%s의 401에는 갱신하지 않는다', async (path) => {
    refresh = loggedOut;
    const error = await apiFetch(path, { method: 'POST' }).catch((e: unknown) => e);
    expect(errorKind(error)).toBe('login');
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});

describe('로그인 상태', () => {
  it('갱신도 401이면 로그인 전이다', async () => {
    refresh = loggedOut;
    await expect(readMember()).resolves.toBeNull();
    expect(callsOf(REFRESH)).toBe(1);
  });

  it('네트워크가 끊긴 것은 로그인 전으로 보지 않는다', async () => {
    refresh = () => {
      throw new TypeError('Failed to fetch');
    };
    await expect(readMember()).rejects.toBeInstanceOf(TypeError);
  });

  it('비우면 다른 데이터는 사라지고 로그인 전이 된다', async () => {
    const queryClient = new QueryClient();
    queryClient.setQueryData(LOGIN_QUERY_KEY, { id: 1 });
    queryClient.setQueryData(['/api/bookings'], ['예약']);
    await forgetMember(queryClient);
    expect(queryClient.getQueryData(['/api/bookings'])).toBeUndefined();
    expect(queryClient.getQueryData(LOGIN_QUERY_KEY)).toBeNull();
  });
});
