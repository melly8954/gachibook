import type { ErrorCode } from '@gachibook/api-types';
import { ApiClientError } from '@gachibook/shared';

/**
 * 업무 규칙으로 거절된 오류를 입력 오류로 바꾼다 (001 FR-011)
 *
 * `field`가 양식에 있는 칸이면 그 칸 아래에, 없는 이름이면 양식 위에 보인다. 다른 오류는 그대로 돌려준다.
 */
export function asFieldError(error: unknown, code: ErrorCode, field: string): unknown {
  if (!(error instanceof ApiClientError) || error.code !== code) {
    return error;
  }
  const { message, details, traceId } = error;
  return new ApiClientError(error.status, {
    code,
    message,
    details,
    traceId: traceId ?? '',
    fieldErrors: [{ field, message }],
  });
}
