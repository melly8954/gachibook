import { useIsFocused } from 'expo-router';
import { useEffect } from 'react';
import { AppState } from 'react-native';

type Refetchable = { refetch: (options: { cancelRefetch: boolean }) => unknown };

/**
 * 보던 화면 그대로 앱으로 돌아온 때에 다시 받는다. 다른 화면에서 돌아올 때는 useRefetchOnFocus가 맡는다
 *
 * 필요한 화면만 쓴다. 모든 화면에 켜지 않는 이유는 queryClient의 `refetchOnWindowFocus`에 있다
 */
export function useRefetchOnForeground({ refetch }: Refetchable) {
  const isFocused = useIsFocused();
  useEffect(() => {
    if (!isFocused) {
      return;
    }
    const subscription = AppState.addEventListener('change', (state) => {
      if (state === 'active') {
        // 이미 다시 받는 중이면 요청을 겹치지 않음
        void refetch({ cancelRefetch: false });
      }
    });
    return () => subscription.remove();
  }, [isFocused, refetch]);
}
