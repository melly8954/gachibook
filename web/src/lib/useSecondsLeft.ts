import { useCallback, useSyncExternalStore } from 'react';

/** 그 시각까지 남은 초. 1초마다 다시 센다 */
export function useSecondsLeft(until: number | null): number {
  const secondsLeft = () => (until === null ? 0 : Math.max(0, Math.ceil((until - Date.now()) / 1000)));
  const subscribe = useCallback(
    (onTick: () => void) => {
      if (until === null) {
        return () => undefined;
      }
      const timer = setInterval(onTick, 1000);
      return () => clearInterval(timer);
    },
    [until],
  );
  return useSyncExternalStore(subscribe, secondsLeft, () => 0);
}
