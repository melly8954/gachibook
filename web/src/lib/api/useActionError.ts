import { ApiClientError, errorKind } from '@gachibook/shared';
import { useCallback } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { useArea } from '@/lib/area/AreaProvider';

import { useLoginRedirect } from './ApiProvider';

/** 저장이나 처리가 실패했을 때의 안내. 화면은 그대로 두고 실패 이유만 알린다 (001 FR-010) */
export function useActionError(): (error: unknown) => void {
  const toast = useToast();
  const { copy } = useArea();
  const redirectIfLoggedOut = useLoginRedirect();
  return useCallback(
    (error) => {
      if (redirectIfLoggedOut(error)) {
        return;
      }
      const hasMessage = error instanceof ApiClientError && error.code !== null && errorKind(error) !== 'csrfRetry';
      toast.error(hasMessage ? error.message : copy.temporaryAction);
    },
    [toast, copy, redirectIfLoggedOut],
  );
}
