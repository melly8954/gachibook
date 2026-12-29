import { useSyncExternalStore } from 'react';

/** 넓은 화면(768px부터). 표시만 다르면 CSS로 나누고, 동작이 다를 때만 쓴다 */
const WIDE = '(min-width: 48rem)';

export const isWide = () => window.matchMedia(WIDE).matches;

const subscribe = (onChange: () => void) => {
  const query = window.matchMedia(WIDE);
  query.addEventListener('change', onChange);
  return () => query.removeEventListener('change', onChange);
};

/** 지금 넓은 화면인지. 서버는 폭을 모르므로 휴대폰 폭으로 본다 */
export const useIsWide = () => useSyncExternalStore(subscribe, isWide, () => false);
