import { AREAS, areaOf, type Area } from '@/lib/area/area';

const BASE = 'http://localhost';

/** 로그인 뒤 돌아갈 경로. 같은 사이트의 같은 영역이 아니면 영역의 첫 화면이다 (001 FR-009) */
export function safeNextPath(next: string | null | undefined, area: Area): string {
  const { home, login } = AREAS[area];
  if (!next?.startsWith('/')) {
    return home;
  }
  // 브라우저는 역슬래시, 탭, 점 경로를 고쳐서 읽으므로 같은 방식으로 해석한 뒤에 판단
  const url = URL.parse(next, BASE);
  if (!url || url.origin !== BASE || url.pathname.startsWith('//')) {
    return home;
  }
  if (areaOf(url.pathname) !== area || url.pathname === login) {
    return home;
  }
  return url.pathname + url.search + url.hash;
}

/** 로그인 뒤 돌아갈 경로. 이미 `next`를 들고 있는 로그인 과정의 화면이면 그 값을 이어 쓴다 */
export const returnPath = (path: string): string => new URL(path, BASE).searchParams.get('next') ?? path;

/** 원래 경로를 담은 그 영역의 로그인 주소 */
export function loginUrl(path: string): string {
  const { login } = AREAS[areaOf(path.split(/[?#]/)[0])];
  return `${login}?next=${encodeURIComponent(returnPath(path))}`;
}
