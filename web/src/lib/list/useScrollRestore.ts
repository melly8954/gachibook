import { useEffect, useLayoutEffect, useRef } from 'react';

const KEY_PREFIX = 'gb_scroll:';

// 뒤로·앞으로 가기로 열린 화면인지. 링크로 새로 연 목록은 맨 위부터 보여야 한다
let openedByHistory = false;
if (typeof window !== 'undefined') {
  const [navigation] = performance.getEntriesByType('navigation') as PerformanceNavigationTiming[];
  openedByHistory = navigation?.type === 'back_forward';
  window.addEventListener('popstate', () => {
    openedByHistory = true;
  });
}

// 저장이 막힌 브라우저에서는 자리만 되돌리지 못하고 목록은 그대로 보여야 함
function readPosition(key: string): number {
  try {
    return Number(sessionStorage.getItem(key));
  } catch {
    return 0;
  }
}

function savePosition(key: string, y: number): void {
  try {
    sessionStorage.setItem(key, String(y));
  } catch {
    // 위와 같음
  }
}

/** 상세에 다녀오면 목록을 보던 자리로 되돌린다. `ready`는 목록 내용이 그려졌는지다 (001 FR-008) */
export function useScrollRestore(ready: boolean) {
  const restored = useRef(false);

  useLayoutEffect(() => {
    if (!ready || restored.current) {
      return;
    }
    restored.current = true;
    const saved = readPosition(KEY_PREFIX + location.pathname + location.search);
    if (openedByHistory && saved > 0) {
      window.scrollTo(0, saved);
    }
    openedByHistory = false;
  }, [ready]);

  useEffect(() => {
    // 화면을 옮긴 뒤에는 주소가 이미 바뀌어 있으므로 열 때의 주소로 저장
    const key = KEY_PREFIX + location.pathname + location.search;
    let y = window.scrollY;
    const onScroll = () => {
      y = window.scrollY;
    };
    const save = () => {
      if (restored.current) {
        savePosition(key, y);
      }
    };
    window.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('pagehide', save);
    return () => {
      window.removeEventListener('scroll', onScroll);
      window.removeEventListener('pagehide', save);
      save();
    };
  }, []);
}
