import { ApiClientError } from '@gachibook/shared';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { apiFetch } from './client';

const response = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });
const ok = (data: unknown) => response(200, { success: true, data, error: null });
const csrfFailure = () =>
  response(403, {
    success: false,
    data: null,
    error: { code: 'CSRF_INVALID', message: '', fieldErrors: null, details: null, traceId: '' },
  });

const fetchMock = vi.fn<typeof fetch>();
const sentToken = (call: number) => new Headers(fetchMock.mock.calls[call][1]?.headers).get('X-XSRF-TOKEN');

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
  document.cookie = 'XSRF-TOKEN=old%3D';
});

afterEach(() => {
  fetchMock.mockReset();
  vi.unstubAllGlobals();
});

it('조회에는 CSRF 헤더를 넣지 않고 data를 꺼낸다', async () => {
  fetchMock.mockResolvedValueOnce(ok('내용'));
  await expect(apiFetch('/api/a')).resolves.toBe('내용');
  expect(sentToken(0)).toBeNull();
});

it('상태를 바꾸는 요청에는 쿠키의 CSRF 토큰과 JSON 본문을 넣는다', async () => {
  fetchMock.mockResolvedValueOnce(ok(null));
  await apiFetch('/api/a', { method: 'PUT', json: { title: '가' } });
  expect(sentToken(0)).toBe('old=');
  expect(fetchMock.mock.calls[0][1]?.body).toBe('{"title":"가"}');
  expect(new Headers(fetchMock.mock.calls[0][1]?.headers).get('Content-Type')).toBe('application/json');
});

it('CSRF 실패면 새 토큰으로 한 번만 더 보낸다', async () => {
  fetchMock.mockImplementationOnce(async () => {
    document.cookie = 'XSRF-TOKEN=new';
    return csrfFailure();
  });
  fetchMock.mockResolvedValueOnce(ok('저장'));
  await expect(apiFetch('/api/a', { method: 'POST' })).resolves.toBe('저장');
  expect(sentToken(1)).toBe('new');

  fetchMock.mockImplementation(async () => csrfFailure());
  await expect(apiFetch('/api/a', { method: 'POST' })).rejects.toBeInstanceOf(ApiClientError);
  expect(fetchMock).toHaveBeenCalledTimes(4);
});
