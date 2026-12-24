import type { ApiError } from '@gachibook/api-types';
import { ApiClientError, errorKind } from '@gachibook/shared';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { apiFetch } from '@/lib/api/client';

import { stageOf, stageUrl, watchActivity } from './session';

const MINUTE = 60_000;

describe('단계별 이동', () => {
  const next = '/admin/operators?role=CONTENT&page=2';
  const kept = `?next=${encodeURIComponent(next)}`;

  it.each([
    ['OTP_REQUIRED', `/admin/login${kept}`],
    ['OTP_ENROLLMENT_REQUIRED', `/admin/login${kept}`],
    ['PASSWORD_CHANGE_REQUIRED', `/admin/account${kept}`],
    ['ACTIVE', next],
  ] as const)('%s면 next를 유지한 채 %s로 간다', (stage, url) => {
    expect(stageUrl(stage, next)).toBe(url);
  });

  it('next가 없거나 다른 영역이면 첫 화면으로 간다', () => {
    expect(stageUrl('ACTIVE', null)).toBe('/admin');
    expect(stageUrl('ACTIVE', '/host')).toBe('/admin');
    expect(stageUrl('PASSWORD_CHANGE_REQUIRED', null)).toBe('/admin/account');
    expect(stageUrl('OTP_REQUIRED', 'https://evil.example/')).toBe('/admin/login');
  });

  it('필요한 단계가 아니라는 409에서 지금 단계를 읽고, 다른 오류는 그대로 둔다', () => {
    const error = (code: string, details: unknown) =>
      new ApiClientError(409, { code, message: '', fieldErrors: null, details, traceId: '' } as ApiError);
    expect(stageOf(error('ALREADY_PROCESSED', { currentStatus: 'OTP_REQUIRED' }))).toBe('OTP_REQUIRED');
    expect(stageOf(error('ALREADY_PROCESSED', { currentStatus: 'INACTIVE' }))).toBeNull();
    expect(stageOf(error('CONFLICT_MODIFIED', null))).toBeNull();
    expect(stageOf(new TypeError('Failed to fetch'))).toBeNull();
  });
});

describe('접근 토큰 갱신', () => {
  const REFRESH = '/api/admin/auth/refresh';
  const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });
  const ok = (data: unknown) => json(200, { success: true, data, error: null });
  const loggedOut = () =>
    json(401, {
      success: false,
      data: null,
      error: { code: 'UNAUTHENTICATED', message: '', fieldErrors: null, details: null, traceId: '' },
    });

  let accessValid: boolean;
  let refreshable: boolean;
  const fetchMock = vi.fn(async (path: string) => {
    await Promise.resolve();
    if (path === REFRESH) {
      accessValid = refreshable;
      return refreshable ? ok({ stage: 'ACTIVE' }) : loggedOut();
    }
    return accessValid ? ok(path) : loggedOut();
  });
  const callsOf = (path: string) => fetchMock.mock.calls.filter(([called]) => called === path).length;

  beforeEach(() => {
    accessValid = false;
    refreshable = true;
    vi.stubGlobal('fetch', fetchMock);
  });
  afterEach(() => {
    fetchMock.mockClear();
    vi.unstubAllGlobals();
  });

  it('401이면 갱신한 뒤 원래 요청을 다시 보낸다', async () => {
    await expect(apiFetch('/api/admin/me')).resolves.toBe('/api/admin/me');
    expect(callsOf(REFRESH)).toBe(1);
    expect(callsOf('/api/admin/me')).toBe(2);
  });

  it('여러 요청이 겹쳐 401을 받아도 갱신은 한 번만 한다', async () => {
    const paths = ['/api/admin/me', '/api/admin/operators', '/api/admin/categories'];
    await expect(Promise.all(paths.map((path) => apiFetch(path)))).resolves.toEqual(paths);
    expect(callsOf(REFRESH)).toBe(1);
  });

  it('갱신 전에 보낸 요청의 401이 갱신 뒤에 와도 다시 갱신하지 않는다', async () => {
    let answerLate: (response: Response) => void = () => undefined;
    fetchMock.mockImplementationOnce(() => new Promise<Response>((resolve) => (answerLate = resolve)));
    const late = apiFetch('/api/admin/operators');
    await apiFetch('/api/admin/me');
    answerLate(loggedOut());
    await expect(late).resolves.toBe('/api/admin/operators');
    expect(callsOf(REFRESH)).toBe(1);
  });

  it('갱신도 401이면 로그인이 필요한 오류로 끝난다', async () => {
    refreshable = false;
    const error = await apiFetch('/api/admin/me').catch((e: unknown) => e);
    expect(errorKind(error)).toBe('login');
    expect(callsOf('/api/admin/me')).toBe(1);
  });

  it('로그인 단계 API와 다른 영역의 401에는 갱신하지 않는다', async () => {
    await expect(apiFetch('/api/admin/auth/session')).rejects.toBeInstanceOf(ApiClientError);
    await expect(apiFetch('/api/me')).rejects.toBeInstanceOf(ApiClientError);
    expect(callsOf(REFRESH)).toBe(0);
  });
});

describe('사용 알림과 자동 로그아웃 확인', () => {
  const notify = vi.fn();
  const checkLogin = vi.fn();
  let stop: () => void;
  const type = () => window.dispatchEvent(new KeyboardEvent('keydown', { key: 'a' }));

  beforeEach(() => {
    vi.useFakeTimers();
    stop = watchActivity({ notify, checkLogin });
  });
  afterEach(() => {
    stop();
    vi.useRealTimers();
    notify.mockReset();
    checkLogin.mockReset();
  });

  it('계속 입력해도 5분에 한 번만 알린다', () => {
    for (let minute = 0; minute < 15; minute++) {
      type();
      vi.advanceTimersByTime(MINUTE);
    }
    expect(notify).toHaveBeenCalledTimes(3);
  });

  it('알린 뒤 입력이 더 있었으면 5분째에 한 번 더 알리고, 입력이 없으면 알리지 않는다', () => {
    vi.advanceTimersByTime(6 * MINUTE);
    expect(notify).not.toHaveBeenCalled();
    type();
    expect(notify).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(MINUTE);
    type();
    vi.advanceTimersByTime(4 * MINUTE - 1);
    expect(notify).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(1);
    expect(notify).toHaveBeenCalledTimes(2);
    vi.advanceTimersByTime(20 * MINUTE);
    expect(notify).toHaveBeenCalledTimes(2);
  });

  it('30분 동안 입력이 없으면 서버에 묻고, 아직 유효하면 1분마다 다시 묻는다', () => {
    vi.advanceTimersByTime(29 * MINUTE);
    type();
    vi.advanceTimersByTime(30 * MINUTE - 1);
    expect(checkLogin).not.toHaveBeenCalled();
    vi.advanceTimersByTime(1);
    expect(checkLogin).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(2 * MINUTE);
    expect(checkLogin).toHaveBeenCalledTimes(3);
    type();
    vi.advanceTimersByTime(29 * MINUTE);
    expect(checkLogin).toHaveBeenCalledTimes(3);
  });

  it('멈춘 뒤에는 알리지도 묻지도 않는다', () => {
    vi.advanceTimersByTime(6 * MINUTE);
    stop();
    type();
    vi.advanceTimersByTime(60 * MINUTE);
    expect(notify).not.toHaveBeenCalled();
    expect(checkLogin).not.toHaveBeenCalled();
  });
});
