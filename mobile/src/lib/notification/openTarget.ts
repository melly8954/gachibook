import { config } from '@/lib/config';

type OpenTarget = { kind: 'app'; path: string } | { kind: 'web'; url: string };

/** 다른 사이트로 읽힐 수 있는 글자(역슬래시, 제어 문자)가 없는 경로 */
const APP_PATH = /^\/(?!\/)[^\\\p{Cc}]*$/u;

/** 앱에 없는 호스트 센터의 경로 */
export const isHostPath = (path: string) => /^\/host(?=[/?#]|$)/.test(path);

/** 알림을 눌렀을 때 여는 곳. 앱에 없는 화면은 휴대폰 브라우저로 웹을 연다 (009 research R4) */
export function openTarget(path: unknown, id: number): OpenTarget | null {
  if (typeof path !== 'string' || !APP_PATH.test(path)) {
    return null;
  }
  return isHostPath(path) || path === '/me/host-application'
    ? { kind: 'web', url: `${config.webUrl}${path}#notification=${id}` }
    : { kind: 'app', path };
}
