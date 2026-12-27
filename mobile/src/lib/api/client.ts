import type { components } from '@gachibook/api-types';
import { ApiClientError, errorKind, parseResponse } from '@gachibook/shared';
import { fetch as streamFetch } from 'expo/fetch';

import { config } from '@/lib/config';
import { clearTokens, readTokens, saveTokens, type LoginTokens } from '@/lib/member/tokenStore';

/** 조회가 이보다 오래 걸리면 응답이 없는 것으로 본다. 앱의 fetch에는 기본 제한 시간이 없다 */
const READ_TIMEOUT_MS = 30_000;

/** 로그인하기 전에 부르는 API. 접근 토큰을 보내지 않고, 401이어도 갱신하지 않는다 */
const AUTH_API = '/api/auth/';

type ApiRequest = {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  headers?: Record<string, string>;
  /** JSON으로 보낼 본문 */
  json?: unknown;
};

/** 서버의 API를 부르고 `data`를 돌려준다. 실패하면 ApiClientError를, 응답이 없으면 일반 오류를 던진다 */
export async function apiFetch<T>(path: string, init: ApiRequest = {}): Promise<T> {
  const tokens = path.startsWith(AUTH_API) ? null : await readTokens();
  try {
    return await request<T>(path, init, tokens?.accessToken);
  } catch (error) {
    if (tokens === null || errorKind(error) !== 'login') {
      throw error;
    }
    const accessToken = await newAccessToken(tokens);
    if (accessToken === null) {
      throw error;
    }
    return request<T>(path, init, accessToken);
  }
}

/** 401을 받은 요청을 다시 보낼 접근 토큰. 로그인이 끝났으면 null이다 (004 screens 3장) */
async function newAccessToken(used: LoginTokens): Promise<string | null> {
  const current = await readTokens();
  // 답을 기다리는 동안 다른 사람이 로그인했으면 앞사람의 요청을 그 사람으로 보내지 않음
  if (current?.refreshToken !== used.refreshToken) {
    return null;
  }
  // 보낸 뒤에 다른 요청이 이미 갱신했으면 그 토큰을 씀
  return current.accessToken === used.accessToken ? refresh(used.refreshToken) : current.accessToken;
}

/** 실시간 연결의 요청. React Native의 fetch는 응답을 나누어 읽지 못해 Expo의 것을 쓴다 (009 research R9) */
export async function openStream(path: string, signal: AbortSignal): Promise<Response> {
  const accessToken = (await readTokens())?.accessToken;
  const response = await streamFetch(config.apiUrl + path, {
    credentials: 'omit',
    signal,
    headers: {
      'X-Client-Type': 'APP',
      Accept: 'text/event-stream',
      ...(accessToken && { Authorization: `Bearer ${accessToken}` }),
    },
  });
  return response as unknown as Response;
}

/** 실시간 연결이 쓰는 접근 토큰 갱신. 로그인을 연장하지 않는다 (009 research R9) */
export async function refreshInBackground(): Promise<void> {
  const tokens = await readTokens();
  if (tokens === null || (await refresh(tokens.refreshToken, true)) === null) {
    throw new ApiClientError(401, null);
  }
}

let refreshing: { refreshToken: string; accessToken: Promise<string | null> } | null = null;

/** 접근 토큰 갱신. 여러 요청이 겹쳐도 한 번만 보낸다 */
function refresh(refreshToken: string, background = false): Promise<string | null> {
  if (refreshing?.refreshToken === refreshToken) {
    return refreshing.accessToken;
  }
  const started = { refreshToken, accessToken: sendRefresh(refreshToken, background) };
  refreshing = started;
  const finish = () => {
    if (refreshing === started) {
      refreshing = null;
    }
  };
  started.accessToken.then(finish, finish);
  return started.accessToken;
}

async function sendRefresh(refreshToken: string, background: boolean): Promise<string | null> {
  const stillLoggedIn = async () => (await readTokens())?.refreshToken === refreshToken;
  try {
    const { tokens } = await request<components['schemas']['LoginResponse']>(`${AUTH_API}refresh`, {
      method: 'POST',
      json: { refreshToken, ...(background && { background }) },
    });
    if (tokens === null || !(await stillLoggedIn())) {
      return null;
    }
    await saveTokens(tokens);
    return tokens.accessToken;
  } catch (error) {
    // 네트워크가 끊긴 것만으로는 로그아웃시키지 않음
    if (errorKind(error) !== 'login') {
      throw error;
    }
    if (await stillLoggedIn()) {
      await clearTokens();
    }
    return null;
  }
}

async function request<T>(
  path: string,
  { method = 'GET', headers, json }: ApiRequest,
  accessToken?: string,
): Promise<T> {
  const controller = new AbortController();
  // 저장과 처리는 서버에서 끝났는지 알 수 없게 되므로 끊지 않음
  const timer = method === 'GET' ? setTimeout(() => controller.abort(), READ_TIMEOUT_MS) : undefined;
  try {
    const response = await fetch(config.apiUrl + path, {
      method,
      ...(json !== undefined && { body: JSON.stringify(json) }),
      // 앱은 쿠키가 아니라 헤더로만 인증한다 (001 research R5)
      credentials: 'omit',
      signal: controller.signal,
      headers: {
        // 토큰을 쿠키가 아니라 본문으로 받게 함 (004 research R2)
        'X-Client-Type': 'APP',
        ...(json !== undefined && { 'Content-Type': 'application/json' }),
        ...(accessToken && { Authorization: `Bearer ${accessToken}` }),
        ...headers,
      },
    });
    return await parseResponse<T>(response);
  } finally {
    clearTimeout(timer);
  }
}
