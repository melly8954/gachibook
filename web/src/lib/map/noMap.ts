import type { MapProvider } from './MapProvider';

/** 지도를 쓰지 않는 설정. 개발과 자동 테스트의 기본값이다 */
export const noMap: MapProvider = {
  enabled: false,
  draw: () => Promise.reject(new Error('지도를 쓰지 않는 설정')),
};
