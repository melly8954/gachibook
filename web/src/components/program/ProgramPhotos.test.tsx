import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { ProgramPhotos } from './ProgramPhotos';

const WIDTH = 300;

// jsdom은 배치와 스크롤을 하지 않으므로 폭을 정하고 바로 옮겨진 것으로 다룸
beforeEach(() => {
  vi.spyOn(Element.prototype, 'clientWidth', 'get').mockReturnValue(WIDTH);
  Element.prototype.scrollTo = function (this: Element, options?: ScrollToOptions | number) {
    this.scrollLeft = (options as ScrollToOptions).left ?? 0;
    fireEvent.scroll(this);
  } as typeof Element.prototype.scrollTo;
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  Reflect.deleteProperty(Element.prototype, 'scrollTo');
});

const show = (count: number) =>
  render(
    <ProgramPhotos
      title="도자기"
      photos={Array.from({ length: count }, (_, index) => ({ url: `/photo-${index}.jpg`, width: 1600, height: 1200 }))}
    />,
  );
const button = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name });

it('버튼으로 넘기고 양 끝에서는 더 넘기지 않는다', () => {
  show(3);
  expect(screen.getByText('1 / 3')).toBeTruthy();
  expect(button('이전 사진').disabled).toBe(true);
  fireEvent.click(button('다음 사진'));
  fireEvent.click(button('다음 사진'));
  expect(screen.getByText('3 / 3')).toBeTruthy();
  expect(button('다음 사진').disabled).toBe(true);
});

it('키보드로 넘긴다', () => {
  show(3);
  const photos = screen.getByRole('group', { name: '도자기 사진' });
  fireEvent.keyDown(photos, { key: 'ArrowRight' });
  expect(screen.getByText('2 / 3')).toBeTruthy();
  fireEvent.keyDown(photos, { key: 'ArrowLeft' });
  fireEvent.keyDown(photos, { key: 'ArrowLeft' });
  expect(screen.getByText('1 / 3')).toBeTruthy();
});

it('큰 사진을 한꺼번에 받지 않게 다음 한 장까지만 불러온다', () => {
  show(4);
  expect(screen.getAllByRole('img')).toHaveLength(2);
  fireEvent.click(button('다음 사진'));
  expect(screen.getAllByRole('img')).toHaveLength(3);
});

it('한 장이면 넘기는 버튼과 순서를 두지 않는다', () => {
  show(1);
  expect(screen.getAllByRole('img')).toHaveLength(1);
  expect(screen.queryByRole('button')).toBeNull();
  expect(screen.queryByText('1 / 1')).toBeNull();
});
