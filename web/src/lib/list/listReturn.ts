import { useEffect, useSyncExternalStore } from 'react';

const KEY_PREFIX = 'gb_list:';

type Visit = { search: string; y: number };

// 돌아가는 링크를 누른 때의 자리. 메뉴로 새로 연 목록은 맨 위부터 보여야 하므로 한 번만 쓴다
let returning: { path: string; y: number } | null = null;

// 저장이 막힌 브라우저에서는 조건과 자리만 되돌리지 못하고 화면은 그대로 보여야 함
function readVisit(path: string): Visit | null {
  try {
    return JSON.parse(sessionStorage.getItem(KEY_PREFIX + path) ?? 'null') as Visit | null;
  } catch {
    return null;
  }
}

function saveVisit(path: string, visit: Visit): void {
  try {
    sessionStorage.setItem(KEY_PREFIX + path, JSON.stringify(visit));
  } catch {
    // 위와 같음
  }
}

/** 마지막으로 본 목록의 주소. `href`에 조건이 있으면 그 조건이 같을 때만 쓴다 */
export function lastListHref(href: string): string {
  const [path, search] = href.split('?');
  const visit = readVisit(path);
  if (!visit) {
    return href;
  }
  const visited = new URLSearchParams(visit.search);
  const matches = [...new URLSearchParams(search)].every(([name, value]) => visited.get(name) === value);
  return matches ? path + visit.search : href;
}

/** 상세에서 돌아갈 목록의 주소 (001 FR-008) */
export function useLastListHref(href: string): string {
  // 서버는 브라우저에 저장한 값을 모르므로 처음에는 조건 없는 주소로 그림
  return useSyncExternalStore(
    subscribeNothing,
    () => lastListHref(href),
    () => href,
  );
}

const subscribeNothing = () => () => undefined;

/** 다음에 여는 이 목록을 보던 자리로 되돌린다 */
export function returnToList(href: string): void {
  const [path] = href.split('?');
  const visit = readVisit(path);
  returning = visit && { path, y: visit.y };
}

/** 관리 목록의 조건과 스크롤 위치를 기억하고, 돌아온 때에 되돌린다. `ready`는 목록이 그려졌는지다 (001 FR-008) */
export function useListReturn(ready: boolean): void {
  useEffect(() => {
    const path = window.location.pathname;
    const save = () => {
      // 화면을 옮긴 뒤 맨 위로 올라가는 스크롤은 이 목록의 것이 아님
      if (window.location.pathname === path) {
        saveVisit(path, { search: window.location.search, y: window.scrollY });
      }
    };
    window.addEventListener('scroll', save, { passive: true });
    // 스크롤하지 않고 조건만 바꾼 뒤 상세로 가도 남게, 링크로 떠나기 직전에도 저장
    window.addEventListener('click', save, { capture: true });
    return () => {
      window.removeEventListener('scroll', save);
      window.removeEventListener('click', save, { capture: true });
    };
  }, []);

  useEffect(() => {
    if (!ready || !returning) {
      return;
    }
    const { path, y } = returning;
    returning = null;
    if (path === window.location.pathname) {
      window.scrollTo(0, y);
    }
  }, [ready]);
}
