import { cleanup, fireEvent, screen } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, expect, it, vi } from 'vitest';

import { renderInHostCenter } from '@/lib/testing';

import { ImagePicker } from './ImagePicker';
import type { UploadedImage } from './useImageUpload';

vi.mock('next/navigation', () => ({ useRouter: () => ({ replace: vi.fn() }) }));

const IMAGES = [1, 2, 3].map((imageId) => ({ imageId, url: `/${imageId}.png`, width: 40, height: 40 }));

function Picker({ max, images }: { max: number; images: UploadedImage[] }) {
  const [value, setValue] = useState(images);
  return <ImagePicker label="사진" purpose="PROGRAM" max={max} value={value} onChange={setValue} />;
}

const order = () => screen.getAllByRole('listitem').flatMap((item) => item.querySelector('img')?.getAttribute('src') ?? []);
const handle = (position: number) => screen.getByRole('button', { name: `${position}번째 사진 순서 바꾸기` });

afterEach(cleanup);

it('첫 번째 사진에만 "대표"가 보인다', () => {
  renderInHostCenter(<Picker max={10} images={IMAGES} />);
  expect(screen.getAllByText('대표')).toHaveLength(1);
  expect(screen.getAllByRole('listitem')[0].textContent).toContain('대표');
});

it('화살표 키로 순서를 바꾸고, 끝에서는 더 옮기지 않는다', () => {
  renderInHostCenter(<Picker max={10} images={IMAGES} />);
  fireEvent.keyDown(handle(3), { key: 'ArrowLeft' });
  expect(order()).toEqual(['/1.png', '/3.png', '/2.png']);
  fireEvent.keyDown(handle(1), { key: 'ArrowRight' });
  expect(order()).toEqual(['/3.png', '/1.png', '/2.png']);
  fireEvent.keyDown(handle(1), { key: 'ArrowLeft' });
  expect(order()).toEqual(['/3.png', '/1.png', '/2.png']);
  expect(screen.getAllByRole('listitem')[0].textContent).toContain('대표');
});

it('사진을 끌면 놓인 자리로 순서가 바뀐다', () => {
  renderInHostCenter(<Picker max={10} images={IMAGES} />);
  // jsdom은 자리를 계산하지 않아, 사진마다 가로 100픽셀씩 차지하는 것으로 둠
  screen.getAllByRole('listitem').forEach((item) => {
    item.getBoundingClientRect = () => {
      const left = [...(item.parentElement?.children ?? [])].indexOf(item) * 100;
      return { left, right: left + 100, top: 0, bottom: 100 } as DOMRect;
    };
  });
  const list = screen.getByRole('list');
  list.setPointerCapture = vi.fn();
  fireEvent.pointerDown(handle(1), { button: 0, pointerId: 1, clientX: 50, clientY: 50 });
  fireEvent.pointerMove(list, { pointerId: 1, clientX: 250, clientY: 50 });
  expect(order()).toEqual(['/2.png', '/3.png', '/1.png']);
  fireEvent.pointerUp(list, { pointerId: 1 });
  fireEvent.pointerMove(list, { pointerId: 1, clientX: 50, clientY: 50 });
  expect(order()).toEqual(['/2.png', '/3.png', '/1.png']);
});

it('한 장만 받을 때는 순서 바꾸기와 "대표"가 없다', () => {
  renderInHostCenter(<Picker max={1} images={IMAGES.slice(0, 1)} />);
  expect(screen.queryByRole('button', { name: /순서 바꾸기/ })).toBeNull();
  expect(screen.queryByText('대표')).toBeNull();
});
