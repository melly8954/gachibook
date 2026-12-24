import { errorKind, parseResponse } from '@gachibook/shared';

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';

type ApiRequest = Omit<RequestInit, 'headers'> & {
  headers?: Record<string, string>;
  /** JSON으로 보낼 본문 */
  json?: unknown;
};

/** 같은 출처의 API를 부르고 `data`를 돌려준다. 실패하면 ApiClientError를 던진다 */
export async function apiFetch<T>(path: string, { json, headers, ...init }: ApiRequest = {}): Promise<T> {
  const changesState = !['GET', 'HEAD'].includes(init.method ?? 'GET');
  const send = () =>
    fetch(path, {
      ...init,
      ...(json !== undefined && { body: JSON.stringify(json) }),
      headers: {
        ...(json !== undefined && { 'Content-Type': 'application/json' }),
        ...(changesState && { [CSRF_HEADER]: csrfToken() }),
        ...headers,
      },
    }).then((response) => parseResponse<T>(response));

  try {
    return await send();
  } catch (error) {
    // CSRF 실패 응답이 새 토큰 쿠키를 함께 주므로 바로 한 번 더 보냄 (001 api-common 2장)
    if (changesState && errorKind(error) === 'csrfRetry') {
      return send();
    }
    throw error;
  }
}

function csrfToken(): string {
  const cookie = document.cookie.split('; ').find((part) => part.startsWith(`${CSRF_COOKIE}=`));
  return cookie ? decodeURIComponent(cookie.slice(CSRF_COOKIE.length + 1)) : '';
}
