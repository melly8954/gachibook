import { ApiClientError, errorKind } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { useArea } from '@/lib/area/AreaProvider';

import { LOGIN_QUERY_KEY, useLoginRedirect } from './ApiProvider';

/**
 * 저장이나 처리가 실패했을 때의 안내. 화면은 그대로 두고 실패 이유만 알린다 (001 FR-010)
 *
 * @param show 짧은 안내가 가려지는 창 안의 양식처럼 다른 곳에 보일 때 쓴다
 */
export function useActionError(show?: (message: string) => void): (error: unknown) => void {
  const toast = useToast();
  const showMessage = show ?? toast.error;
  const { copy } = useArea();
  const redirectIfLoggedOut = useLoginRedirect();
  const queryClient = useQueryClient();
  return useCallback(
    (error) => {
      if (redirectIfLoggedOut(error)) {
        return;
      }
      if (errorKind(error) === 'forbidden') {
        void queryClient.invalidateQueries({ queryKey: LOGIN_QUERY_KEY });
      }
      const hasMessage = error instanceof ApiClientError && error.code !== null && errorKind(error) !== 'csrfRetry';
      showMessage(hasMessage ? error.message : copy.temporaryAction);
    },
    [showMessage, copy, redirectIfLoggedOut, queryClient],
  );
}
