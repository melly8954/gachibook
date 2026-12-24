import { errorKind } from '@gachibook/shared';
import { useIsFocused } from 'expo-router';
import { useEffect, useRef } from 'react';

type Refetchable = { error: unknown; refetch: (options: { cancelRefetch: boolean }) => unknown };

/** 다른 화면에서 돌아올 때 다시 받는다. 앱은 떠난 화면을 남겨 두므로 다시 열어도 새로 받지 않는다 (001 SC-002) */
export function useRefetchOnFocus({ error, refetch }: Refetchable) {
  const isFocused = useIsFocused();
  const opened = useRef(false);
  const loggedOut = useRef(false);
  // 가려진 동안 받은 오류는 돌아올 때 화면에 반영된다. 아래 effect보다 먼저 두어 반영된 값으로 판단한다
  useEffect(() => {
    loggedOut.current = error !== null && errorKind(error) === 'login';
  }, [error]);
  useEffect(() => {
    if (!isFocused) {
      return;
    }
    // 로그인하지 않고 돌아왔을 때 다시 받으면 또 401을 받아 로그인 화면에서 빠져나올 수 없음
    if (opened.current && !loggedOut.current) {
      // 이미 다시 받는 중이면 요청을 겹치지 않음
      void refetch({ cancelRefetch: false });
    }
    opened.current = true;
  }, [isFocused, refetch]);
}
