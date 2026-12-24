import type { ErrorCode } from '@gachibook/api-types';
import { ApiClientError } from '@gachibook/shared';

/** 양식의 칸 이름이 아닌 값. 오류를 양식 위에 보이게 한다 */
export const FORM_TOP = 'form';

/** 제한에 걸린 오류에 담긴, 다시 할 수 있을 때까지 남은 초. 없으면 null */
export const retryAfterSeconds = (error: unknown): number | null =>
  (error instanceof ApiClientError &&
    (error.details as { retryAfterSeconds?: number } | null)?.retryAfterSeconds) ||
  null;

/**
 * 업무 규칙으로 거절된 오류를 입력 오류로 바꾼다 (001 FR-011)
 *
 * `field`가 양식에 있는 칸이면 그 칸 아래에, 없는 이름이면 양식 위에 보인다. 다른 오류는 그대로 돌려준다.
 *
 * @param toMessage 서버의 안내 문구 대신 보일 문구를 만든다
 */
export function asFieldError(
  error: unknown,
  codes: ErrorCode | ErrorCode[],
  field: string,
  toMessage = (error: ApiClientError) => error.message,
): unknown {
  if (!(error instanceof ApiClientError) || error.code === null || ![codes].flat().includes(error.code)) {
    return error;
  }
  const { details, traceId } = error;
  const message = toMessage(error);
  return new ApiClientError(error.status, {
    code: error.code,
    message,
    details,
    traceId: traceId ?? '',
    fieldErrors: [{ field, message }],
  });
}
