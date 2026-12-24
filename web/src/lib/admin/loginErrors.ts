import { asFieldError, FORM_TOP, retryAfterSeconds } from '@/lib/form/asFieldError';

/** 연속 실패로 막힌 오류에 남은 시간을 붙여 양식 위에 보인다. 다른 오류는 그대로 둔다 (002 A-01, FR-005) */
export const withRetryTime = (error: unknown): unknown =>
  asFieldError(error, 'LOGIN_BLOCKED', FORM_TOP, (blocked) => {
    const seconds = retryAfterSeconds(blocked);
    return seconds
      ? `여러 번 틀려 잠시 막혔습니다. ${Math.ceil(seconds / 60)}분 뒤에 다시 시도하십시오.`
      : blocked.message;
  });
