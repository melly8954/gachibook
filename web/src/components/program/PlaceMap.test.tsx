import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { stubDialog } from '@/lib/testing';

import type { PlaceMap } from './PlaceMap';

const ADDRESS = '서울특별시 마포구 와우산로 94';

/** 링크도 화면에 들어왔는지를 지켜보므로 모두에게 알린다 */
let enterScreen: () => void;
let statusOfSearch: string;
const search = vi.fn();
const createMap = vi.fn();
const setZoomable = vi.fn();
const setLevel = vi.fn();
const setCenter = vi.fn();
let isWide: boolean;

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
      setLevel = setLevel;
      setCenter = setCenter;
      getLevel = () => 3;
      constructor(element: HTMLElement, options: object) {
        createMap(options, element);
      }
    },
    Marker: class {},
    CustomOverlay: class {
      constructor({ content }: { content: HTMLElement }) {
        createMap.mock.lastCall![1].append(content);
      }
    },
    event: { addListener: (_map: unknown, _name: string, done: () => void) => (finishDrawing = done) },
  },
};

beforeEach(() => {
  vi.useFakeTimers();
  statusOfSearch = 'OK';
  isWide = true;
  vi.stubGlobal('matchMedia', () => ({ matches: isWide }));
  search.mockClear();
  setLevel.mockClear();
  setCenter.mockClear();
  createMap.mockClear();
  setZoomable.mockClear();
  const watchers: ((entries: { isIntersecting: boolean }[]) => void)[] = [];
  enterScreen = () => act(() => watchers.forEach((notify) => notify([{ isIntersecting: true }])));
  vi.stubGlobal('IntersectionObserver', class {
    constructor(notify: (entries: { isIntersecting: boolean }[]) => void) {
      watchers.push(notify);
    }
    observe() {}
    unobserve() {}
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
  const { AreaProvider } = await import('@/lib/area/AreaProvider');
  const { ToastProvider } = await import('@/components/feedback/Toast');
  render(
    <AreaProvider area="customer">
      <ToastProvider>
        <Fresh roadAddress={ADDRESS} detailAddress="2층" />
      </ToastProvider>
    </AreaProvider>,
  );
}

async function loadScript() {
  enterScreen();
  vi.stubGlobal('kakao', kakao);
  await act(async () => void script()?.dispatchEvent(new Event('load')));
}

const directions = () => screen.getByRole('link', { name: '길찾기' }).getAttribute('href');
const expectAddressOnly = () => {
  expect(map()).toBeNull();
  expect(directions()).toBe(`https://map.kakao.com/link/search/${encodeURIComponent(ADDRESS)}`);
  expect(screen.getAllByText(`${ADDRESS}, 2층`).length).toBeGreaterThan(0);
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
  expect(screen.getAllByText(`${ADDRESS}, 2층`).length).toBeGreaterThan(0);
});

it.each([true, false])('끌기는 넓은 화면(%s)에서만 켜고, 휠과 두 번 눌러 확대하는 것은 늘 막는다', async (wide) => {
  isWide = wide;
  await show('kakao');
  await loadScript();
  expect(createMap).toHaveBeenCalledWith(
    expect.objectContaining({ draggable: wide, disableDoubleClickZoom: true }),
    expect.anything(),
  );
  expect(setZoomable).toHaveBeenCalledWith(false);
});

it('다 그리면 확대·축소 버튼을 두고, 찾은 위치로 길을 찾는다', async () => {
  await show('kakao');
  await loadScript();
  expect(screen.queryByRole('button', { name: '지도 확대' })).toBeNull();
  await act(async () => finishDrawing());
  fireEvent.click(screen.getByRole('button', { name: '지도 확대' }));
  fireEvent.click(screen.getByRole('button', { name: '지도 축소' }));
  expect(setLevel.mock.calls).toEqual([[2], [4]]);
  expect(directions()).toBe(`https://map.kakao.com/link/to/${encodeURIComponent(ADDRESS)},37.5,126.9`);
});

it('마커를 누르면 주소가 남고, 다시 누르면 사라진다', async () => {
  await show('kakao');
  await loadScript();
  const marker = screen.getByRole('button', { name: `장소 주소: ${ADDRESS}, 2층` });
  const isPinned = () => marker.getAttribute('aria-pressed');
  expect(isPinned()).toBe('false');
  fireEvent.click(marker);
  expect(isPinned()).toBe('true');
  fireEvent.click(marker);
  expect(isPinned()).toBe('false');
});

it('움직인 지도를 처음 위치와 크기로 되돌린다', async () => {
  await show('kakao');
  await loadScript();
  await act(async () => finishDrawing());
  fireEvent.click(screen.getByRole('button', { name: '처음 위치로' }));
  expect(setLevel).toHaveBeenLastCalledWith(3);
  expect(setCenter).toHaveBeenCalledOnce();
});

it('크게 보기는 휴대폰 폭에서도 끌 수 있는 지도를 창에 그린다', async () => {
  stubDialog();
  isWide = false;
  await show('kakao');
  expect(screen.queryByRole('button', { name: '크게 보기' })).toBeNull();
  await loadScript();
  await act(async () => finishDrawing());
  expect(createMap.mock.lastCall![0].draggable).toBe(false);
  fireEvent.click(screen.getByRole('button', { name: '크게 보기' }));
  await act(async () => enterScreen());
  expect(createMap.mock.lastCall![0].draggable).toBe(true);
  fireEvent.click(screen.getByRole('button', { name: '닫기' }));
  expect(screen.queryByRole('dialog')).toBeNull();
});

it('상세 주소까지 복사한다', async () => {
  const writeText = vi.fn(async () => undefined);
  vi.stubGlobal('navigator', { clipboard: { writeText } });
  await show('none');
  await act(async () => void fireEvent.click(screen.getByRole('button', { name: '주소 복사' })));
  expect(writeText).toHaveBeenCalledWith(`${ADDRESS}, 2층`);
  expect(screen.getByText('주소를 복사했어요.')).toBeTruthy();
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
