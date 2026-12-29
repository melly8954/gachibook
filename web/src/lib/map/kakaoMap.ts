import type { MapProvider } from './MapProvider';

/** 카카오맵 JavaScript SDK에서 쓰는 부분만 적은 타입 */
type KakaoMaps = {
  load(ready: () => void): void;
  LatLng: new (latitude: number, longitude: number) => object;
  Map: new (
    element: HTMLElement,
    options: { center: object; level: number; draggable: boolean; disableDoubleClickZoom: boolean },
  ) => { setZoomable(on: boolean): void; getLevel(): number; setLevel(level: number): void; setCenter(center: object): void };
  Marker: new (options: { map: object; position: object }) => object;
  CustomOverlay: new (options: {
    map: object;
    position: object;
    content: HTMLElement;
    yAnchor: number;
    zIndex: number;
    clickable: boolean;
  }) => object;
  event: { addListener(target: object, name: string, listener: () => void): void };
  services: {
    Geocoder: new () => {
      addressSearch(address: string, done: (found: { x: string; y: string }[], status: string) => void): void;
    };
  };
};

const SDK_URL = 'https://dapi.kakao.com/v2/maps/sdk.js';
/** 건물과 가까운 길이 보이는 크기 */
const LEVEL = 3;

let loading: Promise<KakaoMaps> | null = null;

/** SDK를 한 번만 불러온다. 실패하면 다음에 다시 시도한다 */
function loadSdk(): Promise<KakaoMaps> {
  loading ??= new Promise<KakaoMaps>((resolve, reject) => {
    const script = document.createElement('script');
    const query = new URLSearchParams({
      appkey: process.env.NEXT_PUBLIC_KAKAO_MAP_KEY ?? '',
      autoload: 'false',
      libraries: 'services',
    });
    script.src = `${SDK_URL}?${query}`;
    script.onload = () => {
      const { maps } = (window as unknown as { kakao: { maps: KakaoMaps } }).kakao;
      maps.load(() => resolve(maps));
    };
    script.onerror = () => {
      loading = null;
      script.remove();
      reject(new Error('카카오맵 스크립트를 받지 못함'));
    };
    document.head.append(script);
  });
  return loading;
}

const findPosition = (maps: KakaoMaps, roadAddress: string) =>
  new Promise<{ latitude: number; longitude: number }>((resolve, reject) => {
    new maps.services.Geocoder().addressSearch(roadAddress, ([found], status) =>
      status === 'OK' && found
        ? resolve({ latitude: Number(found.y), longitude: Number(found.x) })
        : reject(new Error(`주소의 위치를 찾지 못함: ${status}`)),
    );
  });

/**
 * 마커 위에 보이지 않는 버튼을 얹어, 커서를 두거나 초점이 가면 주소를 보인다. 누르면 다시 누를 때까지 남는다
 *
 * 카카오 마커는 키보드로 고를 수 없어 직접 만든 버튼을 쓴다.
 */
function showLabel(maps: KakaoMaps, map: object, position: object, label: string) {
  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'group relative block h-10 w-8';
  button.setAttribute('aria-label', `장소 주소: ${label}`);
  button.setAttribute('aria-pressed', 'false');
  const bubble = document.createElement('span');
  bubble.className =
    'pointer-events-none invisible absolute bottom-full left-1/2 mb-1 w-max max-w-[260px] -translate-x-1/2 rounded-control border border-divider bg-card px-3 py-2 text-caption break-words whitespace-normal text-text shadow-floating group-hover:visible group-focus-visible:visible group-aria-pressed:visible';
  bubble.textContent = label;
  button.append(bubble);
  button.addEventListener('click', () => {
    button.setAttribute('aria-pressed', String(button.getAttribute('aria-pressed') !== 'true'));
  });
  new maps.CustomOverlay({ map, position, content: button, yAnchor: 1, zIndex: 3, clickable: true });
}

/** 카카오맵 */
export const kakaoMap: MapProvider = {
  enabled: true,
  async draw(element, roadAddress, { draggable, label, signal }) {
    const maps = await loadSdk();
    // 그 사이에 화면을 떠났으면 하루 한도가 있는 주소 검색을 부르지 않음
    signal.throwIfAborted();
    const position = await findPosition(maps, roadAddress);
    signal.throwIfAborted();
    const center = new maps.LatLng(position.latitude, position.longitude);
    // 화면을 스크롤하다 지도가 확대되는 것을 막음. setZoomable은 두 번 눌러 확대하는 것을 막지 않음
    const map = new maps.Map(element, { center, level: LEVEL, draggable, disableDoubleClickZoom: true });
    map.setZoomable(false);
    new maps.Marker({ map, position: center });
    if (label) {
      showLabel(maps, map, center, label);
    }
    await new Promise<void>((resolve) => maps.event.addListener(map, 'tilesloaded', resolve));
    // 카카오맵은 단계가 작을수록 크게 보임
    return {
      position,
      zoom: (step) => map.setLevel(map.getLevel() - step),
      reset: () => {
        map.setLevel(LEVEL);
        map.setCenter(center);
      },
    };
  },
};
