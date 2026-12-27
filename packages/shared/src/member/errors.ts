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

/** 탈퇴를 막는 이유 (004 FR-004) */
export type WithdrawalBlocker = 'PUBLIC_PROGRAM' | 'ACTIVE_BOOKING' | 'HOST_ACTIVE_BOOKING';

/** 탈퇴가 거절된 이유. 다른 오류면 비어 있다 (006 program-api 5장) */
export const withdrawalBlockers = (error: unknown): WithdrawalBlocker[] =>
  error instanceof ApiClientError && error.code === 'MEMBER_WITHDRAWAL_BLOCKED'
    ? ((error.details as { reasons?: WithdrawalBlocker[] } | null)?.reasons ?? [])
    : [];

/** 공개 프로그램이 있어 탈퇴가 거절됐는지 */
export const isBlockedByPublicProgram = (error: unknown): boolean =>
  withdrawalBlockers(error).includes('PUBLIC_PROGRAM');
