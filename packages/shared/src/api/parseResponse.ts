import type { ApiError, ApiFieldError, ErrorCode } from '@gachibook/api-types';

/** API 실패. 본문이 ApiResult가 아니면 code가 null이다 */
export class ApiClientError extends Error {
  readonly status: number;
  readonly code: ErrorCode | null;
  readonly fieldErrors: ApiFieldError[] | null;
  readonly details: ApiError['details'];
  readonly traceId: string | null;

  constructor(status: number, error: ApiError | null) {
    super(error?.message ?? '요청을 처리하지 못했어요. 잠시 뒤 다시 시도해 주세요.');
    this.name = 'ApiClientError';
    this.status = status;
    this.code = error?.code ?? null;
    this.fieldErrors = error?.fieldErrors ?? null;
    this.details = error?.details ?? null;
    this.traceId = error?.traceId ?? null;
  }
}

type ApiResult<T> = { success: true; data: T; error: null } | { success: false; data: null; error: ApiError };

/** API 응답에서 `data`를 꺼낸다. 실패면 ApiClientError를 던진다 (001 api-common 2장) */
export async function parseResponse<T>(response: Response): Promise<T> {
  const body: unknown = await response.json().catch(() => null);
  if (!isApiResult<T>(body)) {
    throw new ApiClientError(response.status, null);
  }
  if (!body.success) {
    throw new ApiClientError(response.status, body.error);
  }
  return body.data;
}

function isApiResult<T>(body: unknown): body is ApiResult<T> {
  if (typeof body !== 'object' || body === null || !('success' in body) || !('data' in body) || !('error' in body)) {
    return false;
  }
  return body.success === true || (body.success === false && typeof body.error === 'object' && body.error !== null);
}
