import { ApiClientError } from './parseResponse';

/** 화면이 오류를 처리하는 방법 (001 web-routes 3장) */
export type ErrorKind =
  /** 그 영역의 로그인 화면으로 이동 */
  | 'login'
  /** E-02 권한 없음 */
  | 'forbidden'
  /** CSRF 토큰을 다시 받아 한 번 더 보내고, 또 실패하면 E-03 */
  | 'csrfRetry'
  /** E-01 찾을 수 없음 */
  | 'notFound'
  /** 다른 사용자가 먼저 수정함 */
  | 'conflictModified'
  /** 이미 처리됨. details.currentStatus에 현재 상태가 있다 */
  | 'alreadyProcessed'
  /** 용량 초과 */
  | 'tooLarge'
  /** E-03 일시 오류 */
  | 'temporary'
  /** 오류의 message를 실패 안내로 표시 */
  | 'message';

/** 오류를 화면 처리 방법으로 바꾼다. 응답을 받지 못한 오류는 일시 오류다 */
export function errorKind(error: unknown): ErrorKind {
  if (!(error instanceof ApiClientError)) {
    return 'temporary';
  }
  switch (error.code) {
    case 'CSRF_INVALID':
      return 'csrfRetry';
    case 'CONFLICT_MODIFIED':
      return 'conflictModified';
    case 'ALREADY_PROCESSED':
      return 'alreadyProcessed';
  }
  switch (error.status) {
    case 401:
      return 'login';
    case 403:
      return 'forbidden';
    case 404:
      return 'notFound';
    case 413:
      return 'tooLarge';
  }
  return error.status >= 400 && error.status < 500 ? 'message' : 'temporary';
}
