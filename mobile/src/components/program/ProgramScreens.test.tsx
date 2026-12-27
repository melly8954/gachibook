import type { components } from '@gachibook/api-types';
import { router, Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';
import { Share } from 'react-native';

import ProgramsScreen from '@/app/(tabs)/programs';
import ProgramScreen from '@/app/programs/[programId]';
import BookScreen from '@/app/programs/[programId]/book';
import { ToastProvider } from '@/components/feedback/Toast';
import { ApiProvider } from '@/lib/api/ApiProvider';

jest.mock('react-native-webview', () => ({ WebView: () => null }));

type Schemas = components['schemas'];

const CARD: Schemas['ProgramCard'] = {
  id: 12,
  title: '도자기 정규반',
  coverImageUrl: 'http://files.example/a.jpg',
  category: { id: 1, name: '공예', icon: 'AMPHORA' },
  regionName: '마포구',
  level: 'BEGINNER',
  durationMinutes: 150,
  price: 45000,
  schedule: { firstStartAt: '2027-01-04T14:00:00+09:00' } as Schemas['ProgramCard']['schedule'],
  otherScheduleCount: 2,
  badges: ['SEATS_LOW'],
};

const PROGRAM = {
  id: 12,
  title: '도자기 정규반',
  intro: '접시를 만들어요.',
  images: [{ url: 'http://files.example/a.jpg', width: 1600, height: 1200 }],
  category: { id: 1, name: '공예', icon: 'AMPHORA' },
  type: 'SINGLE',
  level: 'BEGINNER',
  durationMinutes: 150,
  price: 45000,
  confirmMode: 'APPROVAL',
  inclusions: null,
  materials: null,
  place: { roadAddress: '서울특별시 마포구 와우산로 94', detailAddress: '2층', regionName: '마포구' },
  host: { activityName: '흙과손', intro: '공방이에요.', profileImageUrl: null },
  schedules: [
    { id: 1, status: 'OPEN', remainingSeats: 3, sessions: ['2027-01-04T14:00:00+09:00'] },
    { id: 2, status: 'SOLD_OUT', remainingSeats: 0, sessions: ['2027-01-05T14:00:00+09:00'] },
  ],
};

const ok = (data: unknown) => ({ status: 200, json: async () => ({ success: true, data, error: null }) });
const refuse = (status: number, code: string, details: unknown = null) => ({
  status,
  json: async () => ({
    success: false,
    data: null,
    error: { code, message: '', fieldErrors: null, details, traceId: '0' },
  }),
});

let detail: unknown;
const fetchMock = jest.fn(async (input: string) => {
  const { pathname } = new URL(input);
  switch (pathname) {
    case '/api/categories':
      return ok({ items: [{ id: 1, name: '공예', icon: 'AMPHORA' }] });
    case '/api/program-regions':
      return ok({ items: [{ sido: '11', name: '서울', regions: [{ regionCode: '11440', name: '마포구' }] }] });
    case '/api/price-ranges':
      return ok({ items: [] });
    case '/api/programs':
      return ok({ items: [CARD], nextCursor: null, totalElements: 1 });
    default:
      return detail;
  }
});
const searches = () => fetchMock.mock.calls.map(([url]) => new URL(url)).filter((url) => url.pathname === '/api/programs');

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
      programs: ProgramsScreen,
      'programs/[programId]': ProgramScreen,
      'programs/[programId]/book': BookScreen,
      login: () => null,
    },
    { initialUrl },
  );

beforeEach(() => {
  detail = ok(PROGRAM);
  fetchMock.mockClear();
  globalThis.fetch = fetchMock as unknown as typeof fetch;
});
afterEach(() => jest.restoreAllMocks());

describe('C-02 검색', () => {
  it('경로의 조건으로 찾고, 모르는 값은 조건에서 뺀다', async () => {
    await open('/programs?categoryId=1&categoryId=99&level=BEGINNER');
    expect(await screen.findByText('도자기 정규반')).toBeTruthy();
    await waitFor(() => expect(searches().at(-1)?.searchParams.getAll('categoryId')).toEqual(['1']));
    await waitFor(() => expect(router.canGoBack()).toBe(false));
    expect(screen.getByRole('button', { name: '카테고리 1' })).toBeTruthy();
    expect(screen.getByRole('button', { name: '난이도 1' })).toBeTruthy();
  });

  it('고른 조건은 바로 적용되고, 상세에 다녀와도 남는다', async () => {
    await open('/programs');
    await fireEvent.press(await screen.findByRole('button', { name: '예약 가능한 것만' }));
    await waitFor(() => expect(searches().at(-1)?.searchParams.get('bookableOnly')).toBe('true'));

    await fireEvent.press(await screen.findByText('도자기 정규반'));
    expect(await screen.findByText('접시를 만들어요.')).toBeTruthy();
    await act(() => router.back());
    expect(await screen.findByRole('button', { name: '예약 가능한 것만', selected: true })).toBeTruthy();
  });

  it('잇달아 고른 값이 모두 남는다', async () => {
    await open('/programs');
    await fireEvent.press(await screen.findByRole('button', { name: '난이도' }));
    const [first, second] = await screen.findAllByRole('checkbox');
    await fireEvent.press(first!);
    await fireEvent.press(second!);
    await waitFor(() => expect(searches().at(-1)?.searchParams.getAll('level')).toHaveLength(2));
  });
});

describe('C-03 상세', () => {
  it('마감된 일정은 고를 수 없고, 웹 주소를 공유한다', async () => {
    const share = jest.spyOn(Share, 'share').mockResolvedValue({ action: 'sharedAction', activityType: undefined });
    await open('/programs/12');
    const [openSchedule, soldOut] = await screen.findAllByRole('radio');
    await fireEvent.press(soldOut!);
    expect(screen.queryByRole('radio', { checked: true })).toBeNull();
    await fireEvent.press(openSchedule!);
    expect(screen.getByRole('radio', { checked: true })).toBeTruthy();

    await fireEvent.press(screen.getByRole('button', { name: '공유' }));
    expect(share).toHaveBeenCalledWith({ title: '도자기 정규반', message: 'http://localhost:3000/programs/12' });
  });

  it('008: 일정을 골라야 예약할 수 있고, 로그인 전이면 고른 일정을 지닌 채 로그인 화면으로 간다', async () => {
    const app = await open('/programs/12');
    const [openSchedule] = await screen.findAllByRole('radio');
    expect(screen.getByRole('button', { name: '예약하기' })).toBeDisabled();
    await fireEvent.press(openSchedule!);
    await fireEvent.press(screen.getByRole('button', { name: '예약하기' }));
    await waitFor(() => expect(app.getPathname()).toBe('/login'));
    expect(app.getSearchParams()).toEqual({ next: '/programs/12/book?scheduleId=1' });
    // 로그인한 뒤에도 뒤로 가면 보던 프로그램이 나옴
    await act(() => router.dismissTo('/programs/12/book?scheduleId=1' as '/'));
    expect(app.getPathname()).toBe('/programs/12/book');
    await act(() => router.back());
    expect(app.getPathname()).toBe('/programs/12');
  });

  it('일정이 없으면 없다고 안내한다', async () => {
    detail = ok({ ...PROGRAM, schedules: [] });
    await open('/programs/12');
    expect(await screen.findByText('지금 신청할 수 있는 일정이 없어요')).toBeTruthy();
  });

  it('볼 수 없는 프로그램은 같은 카테고리의 목록으로 보낸다', async () => {
    detail = refuse(404, 'PROGRAM_UNAVAILABLE', { categoryId: 1 });
    await open('/programs/12');
    expect(await screen.findByText('지금은 볼 수 없는 프로그램이에요')).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: '같은 카테고리 보기' }));
    expect(await screen.findByRole('button', { name: '카테고리 1' })).toBeTruthy();
  });

  it('없는 프로그램과 숫자가 아닌 번호는 찾을 수 없다고 안내한다', async () => {
    detail = refuse(404, 'NOT_FOUND');
    await open('/programs/12');
    expect(await screen.findByText('페이지를 찾을 수 없어요')).toBeTruthy();
    fetchMock.mockClear();
    await act(() => router.replace({ pathname: '/programs/[programId]', params: { programId: 'abc' } }));
    expect(await screen.findByText('페이지를 찾을 수 없어요')).toBeTruthy();
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
