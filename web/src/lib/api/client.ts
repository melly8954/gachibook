import { ApiClientError, errorKind, parseResponse } from '@gachibook/shared';

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';
const REVOKE_AFTER_MS = 60_000;

/** 로그인 하나의 접근 토큰 갱신 상태 */
type Login = { api: string; authApi: string; refreshCount: number; refreshing: Promise<void> | null };

// 회원 경로가 운영자 경로를 품으므로 운영자를 먼저 찾음
const LOGINS: Login[] = [
  { api: '/api/admin/', authApi: '/api/admin/auth/', refreshCount: 0, refreshing: null },
  { api: '/api/', authApi: '/api/auth/', refreshCount: 0, refreshing: null },
];

type ApiRequest = Omit<RequestInit, 'headers'> & {
  headers?: Record<string, string>;
  /** JSON으로 보낼 본문 */
  json?: unknown;
};

type ReadResponse<T> = (response: Response) => Promise<T>;

/** 같은 출처의 API를 부르고 `data`를 돌려준다. 실패하면 ApiClientError를 던진다 */
export const apiFetch = <T>(path: string, init: ApiRequest = {}): Promise<T> => call<T>(path, init, parseResponse);

/**
 * 파일을 주는 API를 부르고 서버가 정한 이름으로 저장한다. 실패하면 apiFetch와 같은 오류를 던진다 (011 research R11)
 *
 * @returns 파일을 여는 비밀번호. 비밀번호가 없는 파일이면 null
 */
export async function apiDownload(path: string, init: ApiRequest = {}): Promise<{ password: string | null }> {
  const { name, content, password } = await call(path, init, readFile);
  const url = URL.createObjectURL(content);
  const link = document.createElement('a');
  link.href = url;
  link.download = name;
  link.click();
  // 바로 지우면 저장을 시작하지 못하는 브라우저가 있음
  setTimeout(() => URL.revokeObjectURL(url), REVOKE_AFTER_MS);
  return { password };
}

async function readFile(response: Response) {
  const encodedName = /filename\*=UTF-8''([^;]+)/i.exec(response.headers.get('Content-Disposition') ?? '')?.[1];
  if (!response.ok || !encodedName) {
    await parseResponse(response);
    throw new ApiClientError(response.status, null);
  }
  return {
    name: decodeURIComponent(encodedName),
    content: await response.blob(),
    password: response.headers.get('X-File-Password'),
  };
}

async function call<T>(path: string, init: ApiRequest, read: ReadResponse<T>): Promise<T> {
  const login = LOGINS.find(({ api }) => path.startsWith(api));
  const refreshesBefore = login?.refreshCount;
  try {
    return await request(path, init, read);
  } catch (error) {
    if (!login || path.startsWith(login.authApi) || errorKind(error) !== 'login') {
      throw error;
    }
    // 보낸 뒤에 다른 요청이 이미 갱신했으면 다시 보내기만 함
    if (login.refreshCount === refreshesBefore) {
      await refreshToken(login);
    }
    return request(path, init, read);
  }
}

/** 접근 토큰 갱신. 여러 요청이 겹쳐도 한 번만 보낸다 (002 research R3, 004 screens 3장) */
function refreshToken(login: Login, json?: { background: true }): Promise<void> {
  // 웹은 갱신 토큰을 쿠키로 보내므로 본문에 넣지 않음
  login.refreshing ??= request(`${login.authApi}refresh`, { method: 'POST', json }, parseResponse)
    .then(() => void login.refreshCount++)
    .finally(() => (login.refreshing = null));
  return login.refreshing;
}

/** 실시간 연결이 쓰는 회원의 접근 토큰 갱신. 로그인을 연장하지 않는다 (009 research R9) */
export const refreshInBackground = (): Promise<void> => refreshToken(LOGINS[1], { background: true });

async function request<T>(
  path: string,
  { json, headers, ...init }: ApiRequest,
  read: ReadResponse<T>,
): Promise<T> {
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
    }).then(read);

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
