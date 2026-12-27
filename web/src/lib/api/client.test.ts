import { ApiClientError } from '@gachibook/shared';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { apiDownload, apiFetch } from './client';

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
  vi.restoreAllMocks();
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

describe('파일 내려받기', () => {
  const file = (headers: Record<string, string> = {}) =>
    new Response('엑셀', {
      headers: {
        'Content-Disposition': `attachment; filename="=?UTF-8?Q?x?="; filename*=UTF-8''${encodeURIComponent('회원목록_원본_20261227_1400.xlsx')}`,
        ...headers,
      },
    });
  const failure = (status: number, code: string, details: unknown = null) =>
    response(status, {
      success: false,
      data: null,
      error: { code, message: '안내', fieldErrors: null, details, traceId: '' },
    });
  let saved: string[];

  beforeEach(() => {
    saved = [];
    // jsdom에 없음
    URL.createObjectURL = () => 'blob:file';
    URL.revokeObjectURL = () => undefined;
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      saved.push(this.download);
    });
  });

  it('응답 헤더의 한글 이름으로 저장하고 비밀번호를 돌려준다', async () => {
    fetchMock.mockResolvedValueOnce(file({ 'X-File-Password': 'test-password' }));
    await expect(apiDownload('/api/a', { method: 'POST', json: { reason: '정산' } })).resolves.toEqual({
      password: 'test-password',
    });
    expect(saved).toEqual(['회원목록_원본_20261227_1400.xlsx']);
    expect(fetchMock.mock.calls[0][1]?.body).toBe('{"reason":"정산"}');
  });

  it('가린 파일에는 비밀번호가 없다', async () => {
    fetchMock.mockResolvedValueOnce(file());
    await expect(apiDownload('/api/a', { method: 'POST' })).resolves.toEqual({ password: null });
  });

  it('접근 토큰이 만료됐으면 갱신한 뒤 다시 받는다', async () => {
    fetchMock
      .mockResolvedValueOnce(failure(401, 'UNAUTHENTICATED'))
      .mockResolvedValueOnce(ok(null))
      .mockResolvedValueOnce(file());
    await apiDownload('/api/admin/members/exports', { method: 'POST' });
    expect(fetchMock.mock.calls.map(([path]) => path)).toEqual([
      '/api/admin/members/exports',
      '/api/admin/auth/refresh',
      '/api/admin/members/exports',
    ]);
    expect(saved).toHaveLength(1);
  });

  it('CSRF 실패면 새 토큰으로 다시 받는다', async () => {
    fetchMock.mockImplementationOnce(async () => {
      document.cookie = 'XSRF-TOKEN=new';
      return csrfFailure();
    });
    fetchMock.mockResolvedValueOnce(file());
    await apiDownload('/api/a', { method: 'POST' });
    expect(sentToken(1)).toBe('new');
    expect(saved).toHaveLength(1);
  });

  it('실패하면 다른 API와 같은 오류를 던지고 저장하지 않는다', async () => {
    fetchMock.mockResolvedValueOnce(failure(422, 'EXPORT_LIMIT_EXCEEDED', { limit: 10000 }));
    await expect(apiDownload('/api/a', { method: 'POST' })).rejects.toMatchObject({
      status: 422,
      code: 'EXPORT_LIMIT_EXCEEDED',
      details: { limit: 10000 },
    });
    // 서버 앞의 장비가 준 안내 화면을 파일로 저장하지 않음
    fetchMock.mockResolvedValueOnce(new Response('<html></html>'));
    await expect(apiDownload('/api/a', { method: 'POST' })).rejects.toBeInstanceOf(ApiClientError);
    expect(saved).toEqual([]);
  });
});
