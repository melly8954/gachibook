import type { ApiClientError } from '@gachibook/shared';

import { asFieldError } from '@/lib/form/asFieldError';

/** 양식의 칸 이름이 아닌 값. 오류를 양식 위에 보이게 한다 */
export const FORM_TOP = 'form';

/** 연속 실패로 막힌 오류에 남은 시간을 붙여 양식 위에 보인다. 다른 오류는 그대로 둔다 (002 A-01, FR-005) */
export const withRetryTime = (error: unknown): unknown =>
  asFieldError(error, 'LOGIN_BLOCKED', FORM_TOP, ({ message, details }: ApiClientError) => {
    const seconds = (details as { retryAfterSeconds?: number } | null)?.retryAfterSeconds;
    return seconds ? `여러 번 틀려 잠시 막혔습니다. ${Math.ceil(seconds / 60)}분 뒤에 다시 시도하십시오.` : message;
  });
