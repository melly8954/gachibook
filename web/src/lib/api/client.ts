import { errorKind, parseResponse } from '@gachibook/shared';

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';

const OPERATOR_API = '/api/admin/';
const OPERATOR_AUTH_API = '/api/admin/auth/';

type ApiRequest = Omit<RequestInit, 'headers'> & {
  headers?: Record<string, string>;
  /** JSON으로 보낼 본문 */
  json?: unknown;
};

/** 같은 출처의 API를 부르고 `data`를 돌려준다. 실패하면 ApiClientError를 던진다 */
export async function apiFetch<T>(path: string, init: ApiRequest = {}): Promise<T> {
  // TODO: 회원의 접근 토큰 갱신 (specs/004-member-account)
  const refreshable = path.startsWith(OPERATOR_API) && !path.startsWith(OPERATOR_AUTH_API);
  const refreshesBefore = refreshCount;
  try {
    return await request<T>(path, init);
  } catch (error) {
    if (!refreshable || errorKind(error) !== 'login') {
      throw error;
    }
    // 보낸 뒤에 다른 요청이 이미 갱신했으면 다시 보내기만 함
    if (refreshCount === refreshesBefore) {
      await refreshOperatorToken();
    }
    return request<T>(path, init);
  }
}

let refreshCount = 0;
let refreshing: Promise<void> | null = null;

/** 접근 토큰 갱신. 여러 요청이 겹쳐도 한 번만 보낸다 (002 research R3) */
function refreshOperatorToken(): Promise<void> {
  refreshing ??= request(`${OPERATOR_AUTH_API}refresh`, { method: 'POST' })
    .then(() => void refreshCount++)
    .finally(() => (refreshing = null));
  return refreshing;
}

async function request<T>(path: string, { json, headers, ...init }: ApiRequest): Promise<T> {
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
