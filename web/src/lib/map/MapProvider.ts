import { kakaoMap } from './kakaoMap';
import { noMap } from './noMap';

/** 장소 한 곳을 보이는 지도. 업체마다 하나씩 구현한다 (007 research R7) */
export interface MapProvider {
  /** 거짓이면 지도 자리를 두지 않는다 */
  readonly enabled: boolean;
  /**
   * 도로명주소의 위치를 `element`에 그린다. 다 그리면 끝나고, 그리지 못하면 실패한다.
   * `signal`이 끊기면 남은 일을 하지 않는다. 좌표는 어디에도 저장하지 않는다.
   */
  draw(element: HTMLElement, roadAddress: string, signal: AbortSignal): Promise<void>;
}

/** 설정(`NEXT_PUBLIC_MAP_PROVIDER`)으로 고른 지도. 정하지 않으면 쓰지 않는다 */
export const mapProvider: MapProvider = process.env.NEXT_PUBLIC_MAP_PROVIDER === 'kakao' ? kakaoMap : noMap;
