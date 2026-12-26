import { act, cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import type { PlaceMap } from './PlaceMap';

const ADDRESS = '서울특별시 마포구 와우산로 94';

let enterScreen: () => void;
let statusOfSearch: string;
const search = vi.fn();
const createMap = vi.fn();
const setZoomable = vi.fn();

/** 스크립트가 준비된 카카오맵. 그림이 끝났다는 알림은 finishDrawing으로 보낸다 */
let finishDrawing: () => void;
const kakao = {
  maps: {
    load: (ready: () => void) => ready(),
    services: {
      Geocoder: class {
        addressSearch(address: string, done: (found: { x: string; y: string }[], status: string) => void) {
          search(address);
          done(statusOfSearch === 'OK' ? [{ x: '126.9', y: '37.5' }] : [], statusOfSearch);
        }
      },
    },
    LatLng: class {},
    Map: class {
      setZoomable = setZoomable;
      constructor(_element: HTMLElement, options: object) {
        createMap(options);
      }
    },
    Marker: class {},
    event: { addListener: (_map: unknown, _name: string, done: () => void) => (finishDrawing = done) },
  },
};

beforeEach(() => {
  vi.useFakeTimers();
  statusOfSearch = 'OK';
  search.mockClear();
  createMap.mockClear();
  setZoomable.mockClear();
  vi.stubGlobal('IntersectionObserver', class {
    constructor(notify: (entries: { isIntersecting: boolean }[]) => void) {
      enterScreen = () => act(() => notify([{ isIntersecting: true }]));
    }
    observe() {}
    disconnect() {}
  });
});

afterEach(() => {
  cleanup();
  document.head.replaceChildren();
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
  vi.useRealTimers();
  vi.resetModules();
});

const map = () => screen.queryByRole('group', { name: '지도' });
const script = () => document.head.querySelector('script');

/** 설정은 모듈을 읽을 때 정해지므로 테스트마다 새로 읽는다 */
async function show(provider: string) {
  vi.stubEnv('NEXT_PUBLIC_MAP_PROVIDER', provider);
  vi.stubEnv('NEXT_PUBLIC_KAKAO_MAP_KEY', 'test');
  const { PlaceMap: Fresh } = (await import('./PlaceMap')) as { PlaceMap: typeof PlaceMap };
  render(<Fresh roadAddress={ADDRESS} detailAddress="2층" />);
}

async function loadScript() {
  enterScreen();
  vi.stubGlobal('kakao', kakao);
  await act(async () => void script()?.dispatchEvent(new Event('load')));
}

const expectAddressOnly = () => {
  expect(map()).toBeNull();
  expect(screen.getByText(`${ADDRESS}, 2층`)).toBeTruthy();
};

it('지도를 쓰지 않는 설정이면 주소만 보인다', async () => {
  await show('none');
  expectAddressOnly();
});

it('화면에 들어오면 불러와 상세 주소를 뺀 주소로 그린다', async () => {
  await show('kakao');
  expect(map()).toBeTruthy();
  expect(script()).toBeNull();
  await loadScript();
  expect(search.mock.calls).toEqual([[ADDRESS]]);
  await act(async () => finishDrawing());
  await act(async () => vi.advanceTimersByTime(10_000));
  expect(map()).toBeTruthy();
  expect(screen.getByText(`${ADDRESS}, 2층`)).toBeTruthy();
});

it('끌기와 확대를 끈다. 두 번 눌러 확대하는 것도 막는다', async () => {
  await show('kakao');
  await loadScript();
  expect(createMap).toHaveBeenCalledWith(expect.objectContaining({ draggable: false, disableDoubleClickZoom: true }));
  expect(setZoomable).toHaveBeenCalledWith(false);
});

it('스크립트를 받지 못하면 지도 자리를 없앤다', async () => {
  await show('kakao');
  enterScreen();
  await act(async () => void script()?.dispatchEvent(new Event('error')));
  expectAddressOnly();
});

it('주소를 찾지 못하면 지도 자리를 없앤다', async () => {
  statusOfSearch = 'ZERO_RESULT';
  await show('kakao');
  await loadScript();
  expectAddressOnly();
});

it('10초 안에 다 그리지 못하면 지도 자리를 없앤다', async () => {
  await show('kakao');
  await loadScript();
  await act(async () => vi.advanceTimersByTime(9_999));
  expect(map()).toBeTruthy();
  await act(async () => vi.advanceTimersByTime(1));
  expectAddressOnly();
});
