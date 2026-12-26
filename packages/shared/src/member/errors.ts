import { asFieldError, FORM_TOP, retryAfterSeconds } from '../api/asFieldError';
import { ApiClientError } from '../api/parseResponse';

/** 사람이 읽는 남은 시간. 1분까지는 초로, 넘으면 올림한 분으로 적는다 */
export const remainingTime = (seconds: number): string => (seconds <= 60 ? `${seconds}초` : `${Math.ceil(seconds / 60)}분`);

/** 연속 실패로 막힌 오류에 남은 시간을 붙여 양식 위에 보인다. 다른 오류는 그대로 둔다 (004 C-07) */
export const withRetryTime = (error: unknown): unknown =>
  asFieldError(error, 'LOGIN_BLOCKED', FORM_TOP, (blocked) => {
    const seconds = retryAfterSeconds(blocked);
    return seconds ? `여러 번 틀려 잠시 막혔어요. ${remainingTime(seconds)} 뒤에 다시 시도해 주세요.` : blocked.message;
  });

/** 공개 프로그램이 있어 탈퇴가 거절됐는지 (006 program-api 5장) */
export const isBlockedByPublicProgram = (error: unknown): boolean =>
  error instanceof ApiClientError &&
  error.code === 'MEMBER_WITHDRAWAL_BLOCKED' &&
  Boolean((error.details as { reasons?: string[] } | null)?.reasons?.includes('PUBLIC_PROGRAM'));
