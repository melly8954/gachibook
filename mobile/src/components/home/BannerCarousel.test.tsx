import type { components } from '@gachibook/api-types';
import { router, Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import { useState } from 'react';
import { AccessibilityInfo, AppState, ScrollView } from 'react-native';

import { BannerCarousel } from './BannerCarousel';

type Banner = components['schemas']['PublicBanner'];

const WIDTH = 300;
const INTERVAL = 5000;
/** 스크롤이 멎었다고 보는 시간보다 넉넉한 값 */
const SETTLE = 500;

const banner = (id: number, link: Banner['link'] = { type: 'NOTICE', id }): Banner => ({
  id,
  imageUrl: `http://files.example/banner-${id}.jpg`,
  altText: `배너 ${id}`,
  link,
});
const three = [banner(1), banner(2), banner(3)];

// 테스트 환경의 스크롤 뷰는 가짜라 옮기라고 한 자리만 남음
const scrollTo = (ScrollView as unknown as { prototype: { scrollTo: jest.Mock } }).prototype.scrollTo;
const reduceMotion = jest.mocked(AccessibilityInfo.isReduceMotionEnabled);
const screenReader = jest.mocked(AccessibilityInfo.isScreenReaderEnabled);
const listenSetting = jest.mocked(AccessibilityInfo.addEventListener);
const listenApp = jest.mocked(AppState.addEventListener);

let change: (banners: Banner[]) => void;

beforeEach(() => {
  scrollTo.mockClear();
  listenSetting.mockClear();
  listenApp.mockClear();
  reduceMotion.mockResolvedValue(false);
  screenReader.mockResolvedValue(false);
});

const track = () => screen.getByLabelText('배너');
const open = async (banners: Banner[]) => {
  function Home() {
    const [shown, setShown] = useState(banners);
    change = setShown;
    return <BannerCarousel banners={shown} />;
  }
  const app = await renderRouter({
    _layout: () => <Stack screenOptions={{ headerShown: false }} />,
    index: Home,
    programs: () => null,
    'notices/[id]': () => null,
  });
  if (banners.length > 1) {
    await fireEvent(track(), 'layout', { nativeEvent: { layout: { width: WIDTH, height: WIDTH / 2 } } });
  }
  return app;
};

const wait = (ms: number) => act(async () => jest.advanceTimersByTime(ms));
const press = (name: string) => fireEvent.press(screen.getByRole('button', { name }));
const expectShown = (index: number, count = 3) => expect(screen.getByText(`${index} / ${count}`)).toBeTruthy();
/** 마지막으로 옮긴 자리와 밀었는지 */
const lastMove = () => {
  const { x, animated } = scrollTo.mock.lastCall![0];
  return [x / WIDTH, animated];
};
const scroll = (slot: number) =>
  fireEvent(track(), 'scroll', { nativeEvent: { contentOffset: { x: slot * WIDTH, y: 0 } } });
/** 버튼이나 자동으로 넘긴 움직임이 끝나게 한다 */
const settle = async () => {
  await scroll(lastMove()[0]);
  await wait(SETTLE);
};
/** 손으로 밀어 그 자리에 멎게 한다. 밀기 시작하면 누름은 취소로 끝난다 */
const swipeTo = async (slot: number) => {
  await fireEvent(track(), 'touchStart');
  await fireEvent(track(), 'scrollBeginDrag');
  await fireEvent(track(), 'touchCancel');
  await scroll(slot);
  await fireEvent(track(), 'scrollEndDrag');
  await wait(SETTLE);
};
const listeners = (mock: jest.Mock, name: string) =>
  mock.mock.calls.filter(([event]) => event === name).map(([, listener]) => listener);
const emit = (mock: unknown, name: string, value: unknown) =>
  act(async () => listeners(mock as jest.Mock, name).forEach((listener) => listener(value)));

it('첫 배너의 자리에서 시작하고, 버튼으로 넘기면 양 끝이 이어지며 복제본에서 원래 자리로 옮긴다', async () => {
  await open(three);
  expectShown(1);
  expect(lastMove()).toEqual([1, false]);
  await press('이전 배너');
  expectShown(3);
  expect(lastMove()).toEqual([0, true]);
  await settle();
  expect(lastMove()).toEqual([3, false]);
  expectShown(3);
  await scroll(3);
  await press('다음 배너');
  expect(lastMove()).toEqual([4, true]);
  expectShown(1);
  await settle();
  expect(lastMove()).toEqual([1, false]);
  expectShown(1);
});

it('옮기는 도중에 또 넘기면 원래 자리로 옮긴 뒤 넘긴다', async () => {
  await open(three);
  await press('이전 배너');
  scrollTo.mockClear();
  await press('이전 배너');
  expect(scrollTo.mock.calls.map(([{ x, animated }]) => [x / WIDTH, animated])).toEqual([
    [3, false],
    [2, true],
  ]);
  expectShown(2);
});

it('두 장이어도 같은 방향으로 이어진다', async () => {
  await open(three.slice(0, 2));
  await press('다음 배너');
  await settle();
  await press('다음 배너');
  expect(lastMove()).toEqual([3, true]);
  expectShown(1, 2);
});

it('손으로 밀면 멎은 자리의 배너가 되고, 복제본에서 멎으면 원래 자리로 옮긴다', async () => {
  await open(three);
  await swipeTo(2);
  expectShown(2);
  await swipeTo(4);
  expectShown(1);
  expect(lastMove()).toEqual([1, false]);
});

it('밀다가 누른 채 멈추면 손을 뗄 때까지 자리를 옮기지 않는다', async () => {
  await open(three);
  scrollTo.mockClear();
  await fireEvent(track(), 'scrollBeginDrag');
  await scroll(3.8);
  await wait(SETTLE * 3);
  expect(scrollTo).not.toHaveBeenCalled();
  await scroll(4);
  await fireEvent(track(), 'scrollEndDrag');
  await wait(SETTLE);
  expect(lastMove()).toEqual([1, false]);
});

it('보이지 않는 배너와 복제본은 초점을 받지 않고 읽히지 않으며 장수에 들지 않는다', async () => {
  await open(three);
  const names = () => screen.getAllByRole('link').map((link) => link.props.accessibilityLabel);
  expect(names()).toEqual(['배너 1']);
  const all = screen.getAllByRole('link', { includeHiddenElements: true });
  expect(all.map((link) => link.props.accessibilityLabel)).toEqual(['배너 3', '배너 1', '배너 2', '배너 3', '배너 1']);
  expect(all.map((link) => link.props.focusable)).toEqual([false, true, false, false, false]);
  // 링크와 그림이 따로 읽히지 않음
  expect(screen.queryByRole('image')).toBeNull();
  await press('이전 배너');
  await settle();
  expect(names()).toEqual(['배너 3']);
});

it('5초마다 넘어가고 마지막 다음은 처음이며, 저절로 넘어간 것은 알리지 않는다', async () => {
  await open(three);
  const live = () => screen.getByText(/ \/ 3$/).props.accessibilityLiveRegion;
  await wait(INTERVAL - 1);
  expectShown(1);
  await wait(1);
  expectShown(2);
  expect(live()).toBe('none');
  await settle();
  await wait(INTERVAL);
  await settle();
  await wait(INTERVAL);
  expectShown(1);
  await press('다음 배너');
  expect(live()).toBe('polite');
});

it('직접 넘기면 5초를 새로 센다', async () => {
  await open(three);
  await wait(4000);
  await press('다음 배너');
  await wait(4000);
  expectShown(2);
  await wait(1000);
  expectShown(3);
});

it('멈추면 직접 넘겨도 멈춰 있고, 재생을 눌러야 다시 넘어간다', async () => {
  await open(three);
  await press('자동 넘김 멈춤');
  await press('다음 배너');
  await wait(INTERVAL * 2);
  expectShown(2);
  await press('자동 넘김 재생');
  await wait(INTERVAL);
  expectShown(3);
});

it('누르거나 키보드 초점을 둔 동안 멈추고, 끝나면 5초를 새로 센다', async () => {
  await open(three);
  for (const [start, end] of [
    ['touchStart', 'touchEnd'],
    ['focus', 'blur'],
  ]) {
    await wait(4000);
    await fireEvent(track(), start);
    await wait(INTERVAL * 2);
    expectShown(1);
    await fireEvent(track(), end);
    await wait(INTERVAL - 1000);
    expectShown(1);
    await fireEvent(track(), start);
    await fireEvent(track(), end);
  }
  await wait(INTERVAL);
  expectShown(2);
});

it.each([
  ['움직임 줄이기', reduceMotion],
  ['화면 읽기 도구', screenReader],
])('%s를 켰으면 멈춘 채 시작하고, 재생을 누르면 넘어간다', async (_, setting) => {
  setting.mockResolvedValue(true);
  await open(three);
  await wait(INTERVAL * 2);
  expectShown(1);
  await press('자동 넘김 재생');
  await wait(INTERVAL);
  expectShown(2);
});

it('움직임 줄이기면 복제본을 거치지 않고 밀지 않으며 바꾼다', async () => {
  reduceMotion.mockResolvedValue(true);
  await open(three);
  scrollTo.mockClear();
  await press('이전 배너');
  expect(scrollTo.mock.calls).toEqual([[{ x: 3 * WIDTH, animated: false }]]);
  expectShown(3);
});

it.each(['reduceMotionChanged', 'screenReaderChanged'])('보는 중에 설정을 켜면 멈춘다 (%s)', async (event) => {
  await open(three);
  await emit(listenSetting, event, true);
  await wait(INTERVAL * 2);
  expectShown(1);
  expect(screen.getByRole('button', { name: '자동 넘김 재생' })).toBeTruthy();
});

it('백그라운드나 다른 화면에서는 넘어가지 않고, 돌아오면 5초를 새로 센다', async () => {
  await open(three);
  await wait(4000);
  await emit(listenApp, 'change', 'background');
  await wait(INTERVAL * 2);
  expectShown(1);
  await emit(listenApp, 'change', 'active');
  await wait(4000);
  expectShown(1);
  await act(async () => router.push('/programs'));
  await wait(INTERVAL * 2);
  await act(async () => router.back());
  await wait(INTERVAL - 1);
  expectShown(1);
  await wait(1);
  expectShown(2);
});

it('한 장이면 넘기는 줄이 없고 넘어가지 않는다', async () => {
  await open([banner(1)]);
  expect(screen.getAllByRole('link')).toHaveLength(1);
  expect(screen.queryByRole('button')).toBeNull();
  expect(screen.queryByText('1 / 1')).toBeNull();
  await wait(INTERVAL * 2);
  expect(scrollTo).not.toHaveBeenCalled();
});

it('다시 불러오면 보던 배너를 지키고, 없어졌으면 첫 배너를, 한 장이 되면 줄 없이 보인다', async () => {
  await open(three);
  await press('다음 배너');
  await settle();
  await act(async () => change([banner(9), ...three]));
  expectShown(3, 4);
  expect(lastMove()).toEqual([3, false]);
  await act(async () => change([banner(9), banner(3)]));
  expectShown(1, 2);
  expect(lastMove()).toEqual([1, false]);
  await act(async () => change([banner(3)]));
  expect(screen.queryByRole('button')).toBeNull();
  expect(screen.getByRole('link', { name: '배너 3' })).toBeTruthy();
});

it('누르면 연결한 대상으로 가고, 연결하지 않은 배너는 누를 수 없는 그림이다', async () => {
  const app = await open([banner(1, { type: 'CATEGORY', id: 4 }), banner(2, { type: 'NONE', id: null })]);
  await press('다음 배너');
  await settle();
  expect(screen.queryByRole('link')).toBeNull();
  expect(screen.getByRole('image', { name: '배너 2' })).toBeTruthy();
  await press('이전 배너');
  await settle();
  await fireEvent.press(screen.getByRole('link', { name: '배너 1' }));
  expect(app.getPathnameWithParams()).toBe('/programs?categoryId=4');
});
