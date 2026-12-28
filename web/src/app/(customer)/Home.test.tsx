import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea } from '@/lib/testing';

import { Home } from './Home';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }), usePathname: () => '/' }));

type Schemas = components['schemas'];

const program = (id: number, changes: Partial<Schemas['ProgramCard']> = {}): Schemas['ProgramCard'] => ({
  id,
  title: `프로그램 ${id}`,
  hostActivityName: '흙과손',
  coverImageUrl: `/cover-${id}.jpg`,
  category: { id: 1, name: '공예', icon: 'AMPHORA' },
  regionName: '마포구',
  level: 'INTRO',
  durationMinutes: 150,
  price: 45000,
  schedule: { firstStartAt: '2027-01-09T14:00:00+09:00', status: 'OPEN', remainingSeats: 3 },
  otherScheduleCount: 0,
  badges: ['SEATS_LOW'],
  ...changes,
});
const categories = (count: number) =>
  Array.from({ length: count }, (_, index) => ({ id: index + 1, name: `분류${index + 1}`, icon: 'AMPHORA' }));

const FULL: Schemas['Home'] = {
  banners: [{ id: 3, imageUrl: '/banner.jpg', altText: '겨울 공예 모음', link: { type: 'CATEGORY', id: 1 } }],
  recommendedPrograms: [program(1), program(2)],
  upcomingPrograms: [program(3)],
};

let home: Schemas['Home'];
let categoryCount: number;
let failCategories: boolean;

beforeEach(() => {
  home = FULL;
  categoryCount = 8;
  failCategories = false;
  vi.stubGlobal('matchMedia', () => ({ matches: true, addEventListener: vi.fn(), removeEventListener: vi.fn() }));
  vi.stubGlobal('fetch', async (path: string) => {
    if (path === '/api/categories' && failCategories) {
      return new Response('', { status: 503 });
    }
    const data = path === '/api/home' ? home : { items: categories(categoryCount) };
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const open = async () => {
  renderInArea('customer', <Home />);
  await screen.findByRole('heading', { name: '곧 열리는 프로그램' });
};
const section = (name: string) => within(screen.getByRole('region', { name }));

it('배너, 카테고리, 추천, 곧 열리는 프로그램 순으로 보인다', async () => {
  await open();
  await screen.findByRole('link', { name: '분류1' });
  expect(screen.getAllByRole('region').map((region) => region.getAttribute('aria-labelledby') && within(region).getAllByRole('heading')[0].textContent)).toEqual([
    '카테고리',
    '추천 프로그램',
    '곧 열리는 프로그램',
  ]);
  const banner = screen.getByRole('link', { name: '겨울 공예 모음' });
  const first = screen.getByRole('heading', { name: '카테고리' });
  expect(banner.compareDocumentPosition(first) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  expect(section('추천 프로그램').getAllByRole('link').map((link) => link.getAttribute('href'))).toEqual(['/programs/1', '/programs/2']);
  expect(section('곧 열리는 프로그램').getByRole('link', { name: '전체 보기' }).getAttribute('href')).toBe('/programs?bookableOnly=true');
  // 가로 카드도 표시 항목은 같음
  for (const text of ['공예 · 마포구', '입문 · 2시간 30분', '45,000원', '정원 마감 임박']) {
    expect(section('곧 열리는 프로그램').getByText(text)).toBeTruthy();
  }
});

it('카테고리가 8개면 모두 보이고 펼치는 버튼이 없다', async () => {
  await open();
  const link = await section('카테고리').findByRole('link', { name: '분류8' });
  expect(link.getAttribute('href')).toBe('/programs?categoryId=8');
  expect(screen.queryByRole('button', { name: '전체 보기' })).toBeNull();
});

it('카테고리가 9개면 8개만 보이고, 그 자리에서 펼치고 접는다', async () => {
  categoryCount = 9;
  await open();
  await screen.findByRole('link', { name: '분류8' });
  expect(screen.queryByRole('link', { name: '분류9' })).toBeNull();
  fireEvent.click(screen.getByRole('button', { name: '전체 보기' }));
  expect(screen.getByRole('link', { name: '분류9' })).toBeTruthy();
  fireEvent.click(screen.getByRole('button', { name: '접기' }));
  expect(screen.queryByRole('link', { name: '분류9' })).toBeNull();
});

it('카테고리만 실패하면 그 자리에 안내하고, 다시 시도하면 보인다', async () => {
  failCategories = true;
  await open();
  const retry = await section('카테고리').findByRole('button', { name: '다시 시도' });
  expect(screen.getByRole('link', { name: '겨울 공예 모음' })).toBeTruthy();
  expect(section('추천 프로그램').getAllByRole('link')).toHaveLength(2);
  failCategories = false;
  fireEvent.click(retry);
  expect(await screen.findByRole('link', { name: '분류1' })).toBeTruthy();
});

it('배너와 추천이 없으면 숨기고, 곧 열리는 프로그램이 없으면 둘러볼 곳을 안내한다', async () => {
  home = { banners: [], recommendedPrograms: [], upcomingPrograms: [] };
  await open();
  expect(screen.queryByRole('region', { name: '추천 프로그램' })).toBeNull();
  expect(screen.queryByRole('group', { name: '배너' })).toBeNull();
  const upcoming = section('곧 열리는 프로그램');
  expect(upcoming.getByText('지금 신청할 수 있는 프로그램이 없어요')).toBeTruthy();
  expect(upcoming.getByRole('link', { name: '프로그램 둘러보기' }).getAttribute('href')).toBe('/programs');
  expect(upcoming.queryByRole('link', { name: '전체 보기' })).toBeNull();
});

it('다른 탭에서 돌아오면 다시 불러온다', async () => {
  await open();
  home = { ...FULL, recommendedPrograms: [program(7)] };
  fireEvent(window, new Event('visibilitychange'));
  await waitFor(() => expect(screen.getByRole('heading', { name: '프로그램 7' })).toBeTruthy());
});
