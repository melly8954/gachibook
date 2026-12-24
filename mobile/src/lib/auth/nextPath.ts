const HOME = '/';
export const LOGIN_PATH = '/login';

/** 다른 사이트로 읽힐 수 있는 글자(역슬래시, 제어 문자)가 없는 앱 안의 경로 */
const APP_PATH = /^\/(?!\/)[^\\\p{Cc}]*$/u;

/** 로그인 뒤 돌아갈 경로. 앱의 손님 화면이 아니면 첫 화면이다 (001 FR-009) */
export function safeNextPath(next: string | null | undefined): string {
  if (!next || !APP_PATH.test(next)) {
    return HOME;
  }
  const segments = next.split(/[?#]/)[0].split('/').slice(1);
  const rewritten = segments.some((segment) => /^(\.|%2e){1,2}$/i.test(segment));
  // 웹에만 있는 영역과 로그인 화면 자신은 돌아갈 곳이 아님
  if (rewritten || ['host', 'admin', 'login'].includes(segments[0])) {
    return HOME;
  }
  return next;
}

/** 원래 화면 경로를 담은 로그인 화면 경로 */
export const loginHref = (path: string) => `${LOGIN_PATH}?next=${encodeURIComponent(path)}` as const;
