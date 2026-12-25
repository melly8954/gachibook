import { remainingTime } from '@gachibook/shared/member';
import { useCallback, useState } from 'react';

import { useSecondsLeft } from '@/lib/useSecondsLeft';


type Limit = { until: number; rejected: boolean };

/** 메일을 다시 받을 수 있을 때까지의 제한 (004 screens 2장 MAIL_SEND_LIMITED) */
export function useMailLimit() {
  const [limit, setLimit] = useState<Limit | null>(null);
  const seconds = useSecondsLeft(limit?.until ?? null);
  const wait = useCallback(
    (retryAfter: number, rejected = false) => setLimit({ until: Date.now() + retryAfter * 1000, rejected }),
    [],
  );
  const reset = useCallback(() => setLimit(null), []);
  return {
    /** 다시 받을 수 있을 때까지 남은 초. 바로 받을 수 있으면 0 */
    seconds,
    /** 너무 자주 요청해 거절된 동안의 안내 */
    message:
      limit?.rejected && seconds > 0
        ? `메일을 너무 자주 요청했어요. ${remainingTime(seconds)} 뒤에 다시 받을 수 있어요.`
        : undefined,
    wait,
    reset,
  };
}
