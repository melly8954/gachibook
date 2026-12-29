import { kakaoMap } from './kakaoMap';
import { noMap } from './noMap';

/** 그린 지도 */
export type DrawnMap = {
  position: { latitude: number; longitude: number };
  /** 한 단계 확대(1) 또는 축소(-1) */
  zoom(step: 1 | -1): void;
  /** 끌거나 확대한 지도를 처음 위치와 크기로 되돌린다 */
  reset(): void;
};

export type DrawOptions = {
  /** 끌어서 옮길 수 있게 한다. 휠과 두 번 누르기로 확대하는 것은 늘 끈다 */
  draggable: boolean;
  /** 마커에 커서를 두거나 누르면 보일 주소. 화면에만 그리고 지도 업체에 보내지 않는다 */
  label?: string;
  signal: AbortSignal;
};

/** 장소 한 곳을 보이는 지도. 업체마다 하나씩 구현한다 (007 research R7) */
export interface MapProvider {
  /** 거짓이면 지도 자리를 두지 않는다 */
  readonly enabled: boolean;
  /**
   * 도로명주소의 위치를 `element`에 그린다. 다 그리면 끝나고, 그리지 못하면 실패한다.
   * `signal`이 끊기면 남은 일을 하지 않는다. 좌표는 어디에도 저장하지 않는다.
   */
  draw(element: HTMLElement, roadAddress: string, options: DrawOptions): Promise<DrawnMap>;
}

/** 설정(`NEXT_PUBLIC_MAP_PROVIDER`)으로 고른 지도. 정하지 않으면 쓰지 않는다 */
export const mapProvider: MapProvider = process.env.NEXT_PUBLIC_MAP_PROVIDER === 'kakao' ? kakaoMap : noMap;
