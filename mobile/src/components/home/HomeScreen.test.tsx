import type { components } from '@gachibook/api-types';
import { router, Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';
import { AppState } from 'react-native';

import TabsLayout from '@/app/(tabs)/_layout';
import HomeTab from '@/app/(tabs)/index';
import ProgramsScreen from '@/app/(tabs)/programs';
import { ToastProvider } from '@/components/feedback/Toast';
import { ApiProvider } from '@/lib/api/ApiProvider';

type Schemas = components['schemas'];

const program = (id: number): Schemas['ProgramCard'] => ({
  id,
  title: `프로그램 ${id}`,
  hostActivityName: '흙과손',
  coverImageUrl: `http://files.example/cover-${id}.jpg`,
  category: { id: 1, name: '공예', icon: 'AMPHORA' },
  regionName: '마포구',
  level: 'INTRO',
  durationMinutes: 150,
  price: 45000,
  schedule: { firstStartAt: '2027-01-09T14:00:00+09:00', status: 'OPEN', remainingSeats: 3 },
  otherScheduleCount: 0,
  badges: ['SEATS_LOW'],
});
const FULL: Schemas['Home'] = {
  banners: [
    { id: 3, imageUrl: 'http://files.example/b.jpg', altText: '겨울 공예 모음', link: { type: 'NOTICE', id: 7 } },
  ],
  recommendedPrograms: [program(1), program(2)],
  upcomingPrograms: [program(3)],
};

let home: Schemas['Home'];
let categoryCount: number;
let failCategories: boolean;
const fetchMock = jest.fn(async (input: string) => {
  const { pathname } = new URL(input);
  if (pathname === '/api/categories' && failCategories) {
    return { status: 503, json: async () => Promise.reject(new Error()) };
  }
  const items = Array.from({ length: categoryCount }, (_, index) => ({
    id: index + 1,
    name: `분류${index + 1}`,
    icon: 'AMPHORA',
  }));
  const data =
    pathname === '/api/home'
      ? home
      : pathname === '/api/categories'
        ? { items }
        : { items: [], nextCursor: null, totalElements: 0 };
  return { status: 200, json: async () => ({ success: true, data, error: null }) };
});
const listenApp = jest.mocked(AppState.addEventListener);

beforeEach(() => {
  home = FULL;
  categoryCount = 8;
  failCategories = false;
  fetchMock.mockClear();
  listenApp.mockClear();
  globalThis.fetch = fetchMock as unknown as typeof fetch;
});

const open = async () => {
  const app = await renderRouter({
    _layout: () => (
      <ToastProvider>
        <ApiProvider>
          <Stack screenOptions={{ headerShown: false }} />
        </ApiProvider>
      </ToastProvider>
    ),
    '(tabs)/_layout': TabsLayout,
    '(tabs)/index': HomeTab,
    '(tabs)/programs': ProgramsScreen,
    '(tabs)/bookings': () => null,
    '(tabs)/me': () => null,
    'programs/[programId]': () => null,
    'notices/[id]': () => null,
    settings: () => null,
  });
  await screen.findByRole('header', { name: '곧 열리는 프로그램' });
  return app;
};
const lastSearch = () =>
  fetchMock.mock.calls.map(([url]) => new URL(url)).filter(({ pathname }) => pathname === '/api/programs').at(-1)
    ?.searchParams;

it('배너, 카테고리, 추천, 곧 열리는 프로그램을 보이고 누른 곳으로 간다', async () => {
  const app = await open();
  await screen.findByRole('link', { name: '분류1' });
  expect(screen.getAllByRole('header').map((header) => header.props.children)).toEqual([
    '홈',
    '카테고리',
    '추천 프로그램',
    '곧 열리는 프로그램',
  ]);
  // 두 모양 모두 표시 항목은 카드와 같음
  for (const text of ['공예 · 마포구', '입문 · 2시간 30분', '45,000원', '정원 마감 임박']) {
    expect(screen.getAllByText(text)).toHaveLength(3);
  }
  await fireEvent.press(screen.getByRole('link', { name: '겨울 공예 모음' }));
  expect(app.getPathname()).toBe('/notices/7');
  await act(async () => router.back());
  await fireEvent.press(screen.getByText('프로그램 2'));
  expect(app.getPathname()).toBe('/programs/2');
});

it('카테고리와 전체 보기는 전에 고른 조건을 남기지 않고 검색을 연다', async () => {
  await open();
  await fireEvent.press(await screen.findByRole('link', { name: '분류2' }));
  await waitFor(() => expect(lastSearch()?.getAll('categoryId')).toEqual(['2']));
  await act(async () => router.navigate('/'));
  await fireEvent.press(await screen.findByRole('link', { name: '전체 보기' }));
  await waitFor(() => expect(lastSearch()?.get('bookableOnly')).toBe('true'));
  expect(lastSearch()?.getAll('categoryId')).toEqual([]);
});

it('카테고리가 8개면 모두 보이고 펼치는 버튼이 없다', async () => {
  await open();
  expect(await screen.findByRole('link', { name: '분류8' })).toBeTruthy();
  expect(screen.queryByRole('button', { name: '전체 보기' })).toBeNull();
});

it('카테고리가 9개면 8개만 보이고, 그 자리에서 펼치고 접는다', async () => {
  categoryCount = 9;
  await open();
  await screen.findByRole('link', { name: '분류8' });
  expect(screen.queryByRole('link', { name: '분류9' })).toBeNull();
  await fireEvent.press(screen.getByRole('button', { name: '전체 보기' }));
  expect(screen.getByRole('link', { name: '분류9' })).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: '접기' }));
  expect(screen.queryByRole('link', { name: '분류9' })).toBeNull();
});

it('카테고리만 실패하면 그 자리에 안내하고, 다시 시도하면 보인다', async () => {
  failCategories = true;
  await open();
  const retry = await screen.findByRole('button', { name: '다시 시도' });
  expect(screen.getByRole('link', { name: '겨울 공예 모음' })).toBeTruthy();
  expect(screen.getByText('프로그램 1')).toBeTruthy();
  failCategories = false;
  await fireEvent.press(retry);
  expect(await screen.findByRole('link', { name: '분류1' })).toBeTruthy();
});

it('배너와 추천이 없으면 숨기고, 곧 열리는 프로그램이 없으면 둘러볼 곳을 안내한다', async () => {
  home = { banners: [], recommendedPrograms: [], upcomingPrograms: [] };
  const app = await open();
  expect(screen.queryByRole('header', { name: '추천 프로그램' })).toBeNull();
  expect(screen.queryByRole('link', { name: '겨울 공예 모음' })).toBeNull();
  expect(screen.queryByRole('link', { name: '전체 보기' })).toBeNull();
  expect(screen.getByText('지금 신청할 수 있는 프로그램이 없어요')).toBeTruthy();
  await fireEvent.press(screen.getByRole('button', { name: '프로그램 둘러보기' }));
  expect(app.getPathname()).toBe('/programs');
});

it('다른 화면이나 백그라운드에서 돌아오면 다시 불러온다', async () => {
  await open();
  await act(async () => router.push('/settings'));
  home = { ...FULL, recommendedPrograms: [program(8)] };
  await act(async () => router.back());
  expect(await screen.findByText('프로그램 8')).toBeTruthy();

  home = { ...FULL, recommendedPrograms: [program(9)] };
  await act(async () => listenApp.mock.calls.forEach(([, listener]) => listener('active')));
  expect(await screen.findByText('프로그램 9')).toBeTruthy();
});
