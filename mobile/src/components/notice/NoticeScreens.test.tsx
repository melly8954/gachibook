import type { components } from '@gachibook/api-types';
import { router, Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';
import { AppState } from 'react-native';

import NoticeScreen from '@/app/notices/[id]';
import NoticesScreen from '@/app/notices/index';
import SettingsScreen from '@/app/settings';
import { ToastProvider } from '@/components/feedback/Toast';
import { ApiProvider } from '@/lib/api/ApiProvider';

type Schemas = components['schemas'];

// 화면은 한국 시각으로 올해를 정하므로, PC의 시간대와 관계없이 같은 해를 쓰도록 9시간을 더함
const YEAR = new Date(Date.now() + 9 * 60 * 60 * 1000).getUTCFullYear();
const ITEMS: Schemas['PublicNoticeItem'][] = [
  { id: 7, title: '설 연휴 운영 안내', pinned: true, publishedAt: `${YEAR}-01-18T09:00:00+09:00` },
  { id: 5, title: '1차 오픈 안내', pinned: false, publishedAt: '2020-11-01T09:00:00+09:00' },
];

let items: Schemas['PublicNoticeItem'][];
let notice: { status: number; body: unknown };
const ok = (data: unknown) => ({ status: 200, body: { success: true, data, error: null } });
const fetchMock = jest.fn(async (input: string) => {
  const { pathname, searchParams } = new URL(input);
  const keyword = searchParams.get('keyword') ?? '';
  const found = items.filter(({ title }) => title.includes(keyword));
  const { status, body } =
    pathname === '/api/notices' ? ok({ items: found, nextCursor: null, totalElements: found.length }) : notice;
  return { status, json: async () => body };
});

beforeEach(() => {
  items = ITEMS;
  notice = ok({
    ...ITEMS[0],
    body: '쉬는 날이에요.\n\n![운영 시간표](image:12)',
    images: [{ imageId: 12, url: 'http://files.example/12.jpg', width: 1600, height: 900 }],
  });
  fetchMock.mockClear();
  jest.mocked(AppState.addEventListener).mockClear();
  globalThis.fetch = fetchMock as unknown as typeof fetch;
});

const open = (initialUrl: string) =>
  renderRouter(
    {
      _layout: () => (
        <ToastProvider>
          <ApiProvider>
            <Stack screenOptions={{ headerShown: false }} />
          </ApiProvider>
        </ToastProvider>
      ),
      index: () => null,
      settings: SettingsScreen,
      'notices/index': NoticesScreen,
      'notices/[id]': NoticeScreen,
      'terms/[type]': () => null,
    },
    { initialUrl },
  );

it('설정에서 공지 목록과 상세로 간다', async () => {
  const app = await open('/settings');
  const links = screen.getAllByRole('link').map((link) => link.props.accessibilityLabel);
  expect(links).toEqual(['공지사항', '약관 및 개인정보']);
  await fireEvent.press(screen.getByRole('link', { name: '공지사항' }));
  await fireEvent.press(await screen.findByText('설 연휴 운영 안내'));
  expect(app.getPathname()).toBe('/notices/7');
  expect(await screen.findByText('쉬는 날이에요.')).toBeTruthy();
  expect(screen.getByRole('image', { name: '운영 시간표' })).toBeTruthy();
  expect(screen.getByText(/^1월 18일 .*오전 9:00$/)).toBeTruthy();
});

it('목록은 고정 표시와 게시 일시를 보이고, 올해가 아니면 연도를 붙인다', async () => {
  await open('/notices');
  expect(await screen.findByText(/^1월 18일 .*오전 9:00$/)).toBeTruthy();
  expect(screen.getAllByText('고정')).toHaveLength(1);
  expect(screen.getByText('2020년 11월 1일 (일) 오전 9:00')).toBeTruthy();
});

it('제목으로 찾고, 맞는 공지가 없으면 전체로 돌아갈 수 있다', async () => {
  await open('/notices');
  const input = await screen.findByLabelText('공지 제목 검색');
  await fireEvent.changeText(input, ' 없는  공지 ');
  await fireEvent(input, 'submitEditing');
  expect(await screen.findByText('제목에 맞는 공지가 없어요.')).toBeTruthy();
  expect(new URL(fetchMock.mock.lastCall![0]).searchParams.get('keyword')).toBe('없는 공지');
  await fireEvent.press(screen.getByRole('button', { name: '전체 공지 보기' }));
  expect(await screen.findByText('1차 오픈 안내')).toBeTruthy();
  expect(screen.getByLabelText('공지 제목 검색').props.value).toBe('');
});

it('공지가 없으면 없다고 안내한다', async () => {
  items = [];
  await open('/notices');
  expect(await screen.findByText('아직 올라온 공지가 없어요.')).toBeTruthy();
});

it('볼 수 없는 공지와 잘못된 번호는 찾을 수 없음이다', async () => {
  notice = {
    status: 404,
    body: { success: false, data: null, error: { code: 'NOT_FOUND', message: '', fieldErrors: null, details: null, traceId: '0' } },
  };
  await open('/notices/7');
  expect(await screen.findByRole('button', { name: '홈으로' })).toBeTruthy();
  fetchMock.mockClear();
  await act(async () => router.replace('/notices/abc'));
  expect(await screen.findByRole('button', { name: '홈으로' })).toBeTruthy();
  expect(fetchMock).not.toHaveBeenCalled();
});

it('목록과 상세 모두 돌아오면 다시 불러온다', async () => {
  await open('/notices');
  await fireEvent.press(await screen.findByText('설 연휴 운영 안내'));
  await screen.findByText('쉬는 날이에요.');
  const listen = jest.mocked(AppState.addEventListener);
  notice = ok({ ...ITEMS[0], body: '고친 내용이에요.', images: [] });
  await act(async () => listen.mock.calls.forEach(([, listener]) => listener('active')));
  expect(await screen.findByText('고친 내용이에요.')).toBeTruthy();
  items = [{ ...ITEMS[0], title: '고친 제목' }];
  await act(async () => router.back());
  await waitFor(() => expect(screen.getByText('고친 제목')).toBeTruthy());
});
