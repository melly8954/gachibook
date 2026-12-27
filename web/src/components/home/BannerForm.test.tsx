import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog } from '@/lib/testing';

import { BannerCreate, BannerEdit } from './BannerEditor';

type Banner = components['schemas']['AdminBanner'];

const replace = vi.fn();
vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace }), usePathname: () => '/admin/banners/3' }));
// jsdom은 사진을 읽지 못함
vi.mock('@/lib/image/checkImage', () => ({ checkImage: async () => null }));

const WIDE = { imageId: 31, url: 'https://files.example/31.jpg', width: 1600, height: 800 };
const TALL = { imageId: 32, url: 'https://files.example/32.jpg', width: 1600, height: 1200 };
const RATIO_NOTICE = '가로 2:1 비율이 아닙니다. 가운데를 기준으로 잘려 보입니다.';
const HIDDEN_NOTICE = '지금은 손님에게 보이지 않는 대상이라 배너도 숨겨집니다.';

const banner = (changes: Partial<Banner> = {}): Banner => ({
  id: 3,
  image: WIDE,
  altText: '겨울 공예 모음',
  link: { type: 'CATEGORY', id: 1, name: '공예', visible: true },
  startsAt: '2026-12-10T00:00:00Z',
  endsAt: '2027-02-01T00:00:00Z',
  displayOrder: 1,
  status: 'LIVE',
  version: 2,
  ...changes,
});

let current: Banner;
let uploaded: typeof WIDE;
let sent: { method: string; path: string; body: Record<string, unknown> }[];
let searched: string[];

beforeEach(() => {
  stubDialog();
  replace.mockClear();
  current = banner();
  uploaded = WIDE;
  sent = [];
  searched = [];
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    const method = init.method ?? 'GET';
    let data: unknown;
    if (path === '/api/admin/images') {
      data = uploaded;
    } else if (method !== 'GET') {
      sent.push({ method, path, body: init.body ? JSON.parse(String(init.body)) : undefined });
      data = method === 'DELETE' ? null : { ...current, version: 3 };
    } else if (path === '/api/admin/banners/next-order') {
      data = { displayOrder: 5 };
    } else if (path === '/api/admin/categories') {
      data = {
        items: [
          { id: 1, name: '공예', hidden: false },
          { id: 2, name: '요리', hidden: true },
        ],
      };
    } else if (path.startsWith('/api/admin/program-options')) {
      searched.push(path);
      data = {
        items: [
          { id: 12, title: '물레 체험', hostActivityName: '흙과손', visible: true },
          { id: 13, title: '비공개 체험', hostActivityName: '흙과손', visible: false },
        ],
      };
    } else if (path.startsWith('/api/admin/notices?')) {
      searched.push(path);
      data = {
        items: [
          { id: 7, title: '연휴 안내', status: 'PUBLISHED' },
          { id: 8, title: '새해 안내', status: 'SCHEDULED' },
        ],
      };
    } else {
      data = current;
    }
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const field = (name: string) => screen.getByLabelText<HTMLInputElement>(new RegExp(`^${name}`));
const fill = (name: string, value: string) => fireEvent.change(field(name), { target: { value } });
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const upload = () =>
  fireEvent.change(screen.getByLabelText('사진 추가'), {
    target: { files: [new File(['x'], 'a.png', { type: 'image/png' })] },
  });
const openNew = async () => {
  renderInArea('admin', <BannerCreate />);
  await screen.findByLabelText(/^이미지 설명 문구/);
};
const openSaved = async (changes: Partial<Banner> = {}) => {
  current = banner(changes);
  renderInArea('admin', <BannerEdit id="3" />);
  await screen.findByLabelText(/^이미지 설명 문구/);
};

it('2:1이 아닌 이미지는 알리고 잘려 보일 모양을 미리 보이며, 저장은 된다', async () => {
  uploaded = TALL;
  await openNew();
  expect(field('순서').value).toBe('5');
  upload();
  expect(await screen.findByText(RATIO_NOTICE)).toBeTruthy();
  expect(screen.getByRole('img', { name: '손님 화면에 보일 모양' }).getAttribute('src')).toBe(TALL.url);
  fill('이미지 설명 문구', '겨울 공예 모음');
  fill('노출 시작', '2027-01-01T00:00');
  fill('노출 끝', '2027-02-01T00:00');
  click('저장');
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/admin/banners/3'));
  expect(sent).toEqual([
    {
      method: 'POST',
      path: '/api/admin/banners',
      body: {
        imageId: 32,
        altText: '겨울 공예 모음',
        linkType: 'NONE',
        linkId: null,
        startsAt: '2027-01-01T00:00:00+09:00',
        endsAt: '2027-02-01T00:00:00+09:00',
        displayOrder: 5,
      },
    },
  ]);
});

it('2:1 이미지에는 비율 안내가 없고, 저장한 기간은 한국 시각으로 채운다', async () => {
  await openSaved();
  expect(screen.queryByText(RATIO_NOTICE)).toBeNull();
  expect(field('노출 시작').value).toBe('2026-12-10T09:00');
  expect(field('노출 끝').value).toBe('2027-02-01T09:00');
});

it('빠진 값을 알리고 보내지 않는다', async () => {
  await openNew();
  fireEvent.change(field('연결 대상'), { target: { value: 'PROGRAM' } });
  click('저장');
  for (const message of ['이미지를 올리십시오.', '이미지 설명 문구를 입력하십시오.', '연결할 대상을 고르십시오.', '노출 시작을 입력하십시오.', '노출 끝을 입력하십시오.']) {
    expect(await screen.findByText(message)).toBeTruthy();
  }
  expect(sent).toEqual([]);
});

it('프로그램을 찾아 고르고, 손님에게 안 보이는 대상이면 배너도 숨겨진다고 알린다', async () => {
  await openSaved();
  expect(screen.queryByText(HIDDEN_NOTICE)).toBeNull();
  fireEvent.change(field('연결 대상'), { target: { value: 'PROGRAM' } });
  const search = await screen.findByRole('searchbox', { name: '프로그램 검색' });
  fireEvent.change(search, { target: { value: '체험' } });
  fireEvent.keyDown(search, { key: 'Enter' });
  await waitFor(() => expect(searched.at(-1)).toBe(`/api/admin/program-options?keyword=${encodeURIComponent('체험')}`));
  // 검색창의 Enter가 배너를 저장하지 않음
  expect(sent).toEqual([]);
  fireEvent.click(await screen.findByRole('button', { name: /비공개 체험/ }));
  expect(await screen.findByText(HIDDEN_NOTICE)).toBeTruthy();
  click('다시 고르기');
  fireEvent.click(await screen.findByRole('button', { name: /물레 체험/ }));
  expect(screen.queryByText(HIDDEN_NOTICE)).toBeNull();
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0]).toMatchObject({ method: 'PUT', body: { linkType: 'PROGRAM', linkId: 12, version: 2 } });
});

it('공지는 전체 대상만 찾고, 게시 전이면 알린다', async () => {
  await openSaved();
  fireEvent.change(field('연결 대상'), { target: { value: 'NOTICE' } });
  fireEvent.click(await screen.findByRole('button', { name: /새해 안내/ }));
  expect(searched.at(-1)).toContain('audience=ALL');
  expect(await screen.findByText(HIDDEN_NOTICE)).toBeTruthy();
});

it('숨긴 카테고리를 고르면 알린다', async () => {
  await openSaved();
  const category = await screen.findByLabelText<HTMLSelectElement>('카테고리');
  await waitFor(() => expect(category.value).toBe('1'));
  fireEvent.change(category, { target: { value: '2' } });
  expect(await screen.findByText(HIDDEN_NOTICE)).toBeTruthy();
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0].body).toMatchObject({ linkType: 'CATEGORY', linkId: 2 });
});

it('대상이 지워진 배너는 알리고, 대상을 그대로 두고 저장할 수 있다', async () => {
  await openSaved({ link: { type: 'PROGRAM', id: null, name: null, visible: false }, status: 'TARGET_HIDDEN' });
  expect(screen.getByText('삭제된 대상')).toBeTruthy();
  expect(screen.getByText(HIDDEN_NOTICE)).toBeTruthy();
  fill('순서', '3');
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0].body).toMatchObject({ linkType: 'PROGRAM', linkId: null, displayOrder: 3 });
});

it('삭제는 확인 창을 거치고 목록으로 간다', async () => {
  await openSaved();
  click('삭제');
  const dialog = await screen.findByRole('dialog', { name: '배너를 삭제하시겠습니까?' });
  expect(sent).toEqual([]);
  fireEvent.click(within(dialog).getByRole('button', { name: '배너 삭제' }));
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/admin/banners'));
  expect(sent[0]).toMatchObject({ method: 'DELETE', path: '/api/admin/banners/3?version=2' });
});
