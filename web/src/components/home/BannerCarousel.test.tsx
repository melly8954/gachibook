import type { components } from '@gachibook/api-types';
import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { BannerCarousel } from './BannerCarousel';

type Banner = components['schemas']['PublicBanner'];

const WIDTH = 300;
const INTERVAL = 5000;
/** 스크롤이 멎었다고 보는 시간보다 넉넉한 값 */
const SETTLE = 500;

const banner = (id: number, link: Banner['link'] = { type: 'NOTICE', id }): Banner => ({
  id,
  imageUrl: `/banner-${id}.jpg`,
  altText: `배너 ${id}`,
  link,
});
const three = [banner(1), banner(2), banner(3)];

let reduced: boolean;
let onReducedChange: (() => void) | undefined;
let scrolls: ScrollToOptions[];
let hidden: boolean;

// jsdom은 배치와 스크롤을 하지 않으므로 폭을 정하고 바로 옮겨진 것으로 다룸
beforeEach(() => {
  vi.useFakeTimers();
  reduced = false;
  hidden = false;
  scrolls = [];
  vi.stubGlobal('matchMedia', () => ({
    get matches() {
      return reduced;
    },
    addEventListener: (_: string, listener: () => void) => (onReducedChange = listener),
    removeEventListener: () => (onReducedChange = undefined),
  }));
  vi.spyOn(document, 'hidden', 'get').mockImplementation(() => hidden);
  vi.spyOn(Element.prototype, 'clientWidth', 'get').mockReturnValue(WIDTH);
  Element.prototype.scrollTo = function (this: Element, options?: ScrollToOptions | number) {
    scrolls.push(options as ScrollToOptions);
    this.scrollLeft = (options as ScrollToOptions).left ?? 0;
    fireEvent.scroll(this);
  } as typeof Element.prototype.scrollTo;
});
afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  Reflect.deleteProperty(Element.prototype, 'scrollTo');
});

const wait = (ms: number) => act(() => vi.advanceTimersByTime(ms));
const button = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name });
const track = () => screen.getByRole('group', { name: '배너' });
const slot = () => track().scrollLeft / WIDTH;
const expectShown = (index: number, count = 3) => expect(screen.getByText(`${index} / ${count}`)).toBeTruthy();
/** 초점을 받을 수 있는 배너 */
const reachable = () =>
  [...track().children].filter((item) => !item.hasAttribute('inert')).map((item) => item.querySelector('img')?.alt);
// Testing Library는 inert를 가려내지 않음
/** 지금 보이는 배너 */
const current = () => within(track().querySelector<HTMLElement>(':scope > :not([inert])')!);
/** 손으로 밀어 그 자리에 멎게 한다 */
const swipeTo = (to: number) => {
  fireEvent.touchStart(track());
  track().scrollLeft = to * WIDTH;
  fireEvent.scroll(track());
  fireEvent.touchEnd(track());
  wait(SETTLE);
};
/** 마우스로 누르면 초점은 가지만 키보드로 온 초점은 아니다 */
const focusByMouse = (element: HTMLElement) => {
  const matches = element.matches.bind(element);
  vi.spyOn(element, 'matches').mockImplementation((selector) => selector !== ':focus-visible' && matches(selector));
  act(() => element.focus());
};

it('버튼으로 넘기고 양 끝이 이어지며, 이어 보이려고 둔 복제본에서 원래 자리로 옮긴다', () => {
  render(<BannerCarousel banners={three} />);
  expectShown(1);
  expect(slot()).toBe(1);
  fireEvent.click(button('이전 배너'));
  expectShown(3);
  expect(slot()).toBe(0);
  wait(SETTLE);
  expect(slot()).toBe(3);
  expect(scrolls.at(-1)?.behavior).toBe('instant');
  expectShown(3);
  fireEvent.click(button('다음 배너'));
  expect(slot()).toBe(4);
  expectShown(1);
  wait(SETTLE);
  expect(slot()).toBe(1);
  expectShown(1);
});

it('옮기는 도중에 또 넘기면 원래 자리로 옮긴 뒤 넘긴다', () => {
  render(<BannerCarousel banners={three} />);
  fireEvent.click(button('이전 배너'));
  scrolls = [];
  fireEvent.click(button('이전 배너'));
  expect(scrolls.map(({ left, behavior }) => [left! / WIDTH, behavior])).toEqual([
    [3, 'instant'],
    [2, 'smooth'],
  ]);
  expectShown(2);
});

it('두 장이어도 같은 방향으로 이어진다', () => {
  render(<BannerCarousel banners={three.slice(0, 2)} />);
  fireEvent.click(button('다음 배너'));
  wait(SETTLE);
  fireEvent.click(button('다음 배너'));
  expect(slot()).toBe(3);
  expectShown(1, 2);
});

it('화살표 키로 넘기고, 링크에 있던 초점은 배너 묶음에 남는다', () => {
  render(<BannerCarousel banners={three} />);
  act(() => current().getByRole('link').focus());
  fireEvent.keyDown(document.activeElement!, { key: 'ArrowRight' });
  expectShown(2);
  expect(document.activeElement).toBe(track());
  fireEvent.keyDown(track(), { key: 'ArrowLeft' });
  fireEvent.keyDown(track(), { key: 'ArrowLeft' });
  expectShown(3);
  wait(SETTLE);
  expectShown(3);
  expect(document.activeElement).toBe(track());
});

it('손으로 밀면 멎은 자리의 배너가 되고, 복제본에서 멎으면 원래 자리로 옮긴다', () => {
  render(<BannerCarousel banners={three} />);
  swipeTo(2);
  expectShown(2);
  swipeTo(4);
  expectShown(1);
  expect(slot()).toBe(1);
});

it('보이지 않는 배너와 복제본은 초점을 받지 않고 읽히지 않으며 장수에 들지 않는다', () => {
  render(<BannerCarousel banners={three} />);
  expect(track().children).toHaveLength(5);
  expect(reachable()).toEqual(['배너 1']);
  fireEvent.click(button('이전 배너'));
  wait(SETTLE);
  expect(reachable()).toEqual(['배너 3']);
  expectShown(3);
});

it('5초마다 넘어가고 마지막 다음은 처음이며, 저절로 넘어간 것은 알리지 않는다', () => {
  render(<BannerCarousel banners={three} />);
  const live = () => screen.getByText(/ \/ 3$/).getAttribute('aria-live');
  wait(INTERVAL - 1);
  expectShown(1);
  wait(1);
  expectShown(2);
  expect(live()).toBe('off');
  wait(INTERVAL);
  wait(INTERVAL);
  expectShown(1);
  fireEvent.click(button('다음 배너'));
  expect(live()).toBe('polite');
  wait(INTERVAL);
  expect(live()).toBe('off');
});

it('직접 넘기면 5초를 새로 센다', () => {
  render(<BannerCarousel banners={three} />);
  wait(4000);
  fireEvent.click(button('다음 배너'));
  wait(4000);
  expectShown(2);
  wait(1000);
  expectShown(3);
});

it('멈추면 직접 넘겨도 멈춰 있고, 재생을 눌러야 다시 넘어간다', () => {
  render(<BannerCarousel banners={three} />);
  fireEvent.click(button('자동 넘김 멈춤'));
  fireEvent.click(button('다음 배너'));
  wait(INTERVAL * 2);
  expectShown(2);
  fireEvent.click(button('자동 넘김 재생'));
  wait(INTERVAL);
  expectShown(3);
});

it('밀다가 누른 채 멈추면 손을 뗄 때까지 자리를 옮기지 않는다', () => {
  render(<BannerCarousel banners={three} />);
  fireEvent.touchStart(track());
  track().scrollLeft = 1.4 * WIDTH;
  fireEvent.scroll(track());
  wait(SETTLE * 3);
  expect(slot()).toBe(1.4);
  track().scrollLeft = 2 * WIDTH;
  fireEvent.touchEnd(track());
  wait(SETTLE);
  expectShown(2);
});

it('누르고 있거나 마우스를 올린 동안 멈추고, 끝나면 5초를 새로 센다', () => {
  render(<BannerCarousel banners={three} />);
  wait(4000);
  fireEvent.touchStart(track());
  wait(INTERVAL * 2);
  expectShown(1);
  fireEvent.touchEnd(track());
  wait(INTERVAL - 1);
  expectShown(1);
  wait(1);
  expectShown(2);
  fireEvent.pointerEnter(track(), { pointerType: 'mouse' });
  wait(INTERVAL * 2);
  expectShown(2);
  fireEvent.pointerLeave(track(), { pointerType: 'mouse' });
  wait(INTERVAL);
  expectShown(3);
});

it('터치 뒤에 남은 올림은 멈추는 이유가 아니다', () => {
  render(<BannerCarousel banners={three} />);
  fireEvent.pointerEnter(track(), { pointerType: 'touch' });
  wait(INTERVAL);
  expectShown(2);
});

it('키보드 초점이 그림이나 버튼에 있는 동안 멈추고, 버튼을 마우스로 누른 것은 멈추지 않는다', () => {
  render(<BannerCarousel banners={three} />);
  act(() => button('다음 배너').focus());
  wait(INTERVAL * 2);
  expectShown(1);
  // 묶음 안에서 옮겨도 멈춰 있음
  act(() => track().focus());
  wait(INTERVAL * 2);
  expectShown(1);
  act(() => track().blur());
  wait(INTERVAL);
  expectShown(2);
  focusByMouse(button('다음 배너'));
  wait(INTERVAL);
  expectShown(3);
});

it('움직임 줄이기면 멈춘 채 시작해 밀지 않고 바꾸며, 재생을 누르면 넘어간다', () => {
  reduced = true;
  render(<BannerCarousel banners={three} />);
  wait(INTERVAL * 2);
  expectShown(1);
  scrolls = [];
  fireEvent.click(button('이전 배너'));
  // 복제본을 거치지 않음
  expect(scrolls).toEqual([{ left: 3 * WIDTH, behavior: 'instant' }]);
  fireEvent.click(button('자동 넘김 재생'));
  wait(INTERVAL);
  expectShown(1);
});

it('보는 중에 움직임 줄이기를 켜면 멈춘다', () => {
  render(<BannerCarousel banners={three} />);
  reduced = true;
  act(() => onReducedChange?.());
  wait(INTERVAL * 2);
  expectShown(1);
  expect(button('자동 넘김 재생')).toBeTruthy();
});

it('홈이 보이지 않는 동안 넘어가지 않고, 돌아오면 5초를 새로 센다', () => {
  render(<BannerCarousel banners={three} />);
  wait(4000);
  hidden = true;
  fireEvent(document, new Event('visibilitychange'));
  wait(INTERVAL * 3);
  expectShown(1);
  hidden = false;
  fireEvent(document, new Event('visibilitychange'));
  wait(INTERVAL - 1);
  expectShown(1);
  wait(1);
  expectShown(2);
});

it('한 장이면 넘기는 줄이 없고 넘어가지 않는다', () => {
  render(<BannerCarousel banners={[banner(1)]} />);
  expect(screen.getAllByRole('img')).toHaveLength(1);
  expect(screen.queryByRole('button')).toBeNull();
  expect(screen.queryByText('1 / 1')).toBeNull();
  scrolls = [];
  wait(INTERVAL * 2);
  expect(scrolls).toEqual([]);
});

it('다시 불러오면 보던 배너를 지키고, 없어졌으면 첫 배너를, 한 장이 되면 줄 없이 보인다', () => {
  const { rerender } = render(<BannerCarousel banners={three} />);
  fireEvent.click(button('다음 배너'));
  wait(SETTLE);
  rerender(<BannerCarousel banners={[banner(9), ...three]} />);
  expectShown(3, 4);
  expect(slot()).toBe(3);
  rerender(<BannerCarousel banners={[banner(9), banner(3)]} />);
  expectShown(1, 2);
  expect(slot()).toBe(1);
  rerender(<BannerCarousel banners={[banner(3)]} />);
  expect(screen.queryByRole('button')).toBeNull();
  expect(screen.getByRole('img', { name: '배너 3' })).toBeTruthy();
});

it('누르면 연결한 대상으로 가고, 연결하지 않은 배너는 누를 수 없는 그림이다', () => {
  render(<BannerCarousel banners={[banner(1, { type: 'CATEGORY', id: 4 }), banner(2, { type: 'NONE', id: null })]} />);
  expect(current().getByRole('link', { name: '배너 1' }).getAttribute('href')).toBe('/programs?categoryId=4');
  fireEvent.click(button('다음 배너'));
  wait(SETTLE);
  expect(current().queryByRole('link')).toBeNull();
  expect(current().getByRole('img', { name: '배너 2' })).toBeTruthy();
});
