import { parseResponse } from '@gachibook/shared';

import { readAccessToken } from '@/lib/auth/accessToken';
import { config } from '@/lib/config';

/** 조회가 이보다 오래 걸리면 응답이 없는 것으로 본다. 앱의 fetch에는 기본 제한 시간이 없다 */
const READ_TIMEOUT_MS = 30_000;

type ApiRequest = {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  headers?: Record<string, string>;
  /** JSON으로 보낼 본문 */
  json?: unknown;
};

/** 서버의 API를 부르고 `data`를 돌려준다. 실패하면 ApiClientError를, 응답이 없으면 일반 오류를 던진다 */
export async function apiFetch<T>(path: string, { method = 'GET', headers, json }: ApiRequest = {}): Promise<T> {
  const token = await readAccessToken();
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
        ...(json !== undefined && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
        ...headers,
      },
    });
    return await parseResponse<T>(response);
  } finally {
    clearTimeout(timer);
  }
}
