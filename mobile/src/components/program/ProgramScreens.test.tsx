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
  hostActivityName: '흙과손',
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
  maxPartySize: 4,
  inclusions: null,
  materials: null,
  place: { roadAddress: '서울특별시 마포구 와우산로 94', detailAddress: '2층', regionName: '마포구' },
  host: {
    id: 7,
    activityName: '흙과손',
    intro: '공방이에요.',
    profileImageUrl: null,
    activeSince: '2026-12',
    spaceImageUrls: ['http://files.example/space.jpg'],
  },
  schedules: [
    { id: 1, status: 'OPEN', remainingSeats: 3, sessions: ['2099-01-05T14:00:00+09:00', '2099-01-12T14:00:00+09:00'] },
    { id: 2, status: 'SOLD_OUT', remainingSeats: 0, sessions: ['2099-01-06T14:00:00+09:00'] },
  ],
};

const REGIONS = [
  { sido: '11', name: '서울특별시', regions: [{ regionCode: '11440', name: '마포구' }] },
  { sido: '26', name: '부산광역시', regions: [{ regionCode: '26350', name: '해운대구' }] },
];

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
      return ok({ items: REGIONS });
    case '/api/program-hosts':
      return ok({ items: [{ id: 7, activityName: '흙과손' }] });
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

  it('여러 시·도의 지역을 함께 고른다', async () => {
    await open('/programs?sido=11&regionCode=11440');
    await fireEvent.press(await screen.findByRole('button', { name: '지역 1' }));
    expect(await screen.findByRole('checkbox', { name: '서울 전체', checked: 'mixed' })).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: '부산' }));
    await fireEvent.press(screen.getByRole('checkbox', { name: '부산 전체' }));
    await waitFor(() => expect(searches().at(-1)?.searchParams.getAll('sido')).toEqual(['26']));
    expect(searches().at(-1)?.searchParams.getAll('regionCode')).toEqual(['11440']);
    expect(await screen.findByRole('button', { name: '서울 마포구 해제', hidden: true })).toBeTruthy();
  });
});

describe('C-03 상세', () => {
  it('호스트의 프로그램만 보는 목록으로 간다', async () => {
    await open('/programs/12');
    expect(await screen.findByText('프로그램 1개 · 2026년 12월부터 활동')).toBeTruthy();
    // 보고 있는 프로그램뿐이면 다른 프로그램 자리를 두지 않음
    expect(screen.queryByText('이 호스트의 다른 프로그램')).toBeNull();
    await fireEvent.press(screen.getByRole('button', { name: '프로그램 모두 보기' }));
    expect(await screen.findByRole('button', { name: '호스트: 흙과손 해제' })).toBeTruthy();
    expect(searches().at(-1)?.searchParams.get('hostId')).toBe('7');
  });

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
    expect(app.getSearchParams()).toEqual({ next: '/programs/12/book?scheduleId=1&people=1' });
    // 로그인한 뒤에도 뒤로 가면 보던 프로그램이 나옴
    await act(() => router.dismissTo('/programs/12/book?scheduleId=1' as '/'));
    expect(app.getPathname()).toBe('/programs/12/book');
    await act(() => router.back());
    expect(app.getPathname()).toBe('/programs/12');
  });

  it('고른 일정의 모든 날짜를 보이고, 남은 자리까지 고른 인원을 신청 화면으로 넘긴다', async () => {
    const app = await open('/programs/12');
    const [openSchedule] = await screen.findAllByRole('radio');
    expect(screen.getByText(/^2회 · 매주 월요일 · .*까지$/)).toBeTruthy();
    expect(screen.getByRole('button', { name: '한 명 더하기' })).toBeDisabled();
    await fireEvent.press(openSchedule!);
    expect(screen.getByText('12일 (월)')).toBeTruthy();
    // 1회 최대 4명이지만 3자리만 남음
    await fireEvent.press(screen.getByRole('button', { name: '한 명 더하기' }));
    await fireEvent.press(screen.getByRole('button', { name: '한 명 더하기' }));
    expect(screen.getByRole('button', { name: '한 명 더하기' })).toBeDisabled();
    expect(screen.getByText('135,000원')).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: '예약하기' }));
    await waitFor(() => expect(app.getSearchParams()).toEqual({ next: '/programs/12/book?scheduleId=1&people=3' }));
  });

  it('일정이 두 달 이상이면 월 버튼으로 한 달씩 보인다', async () => {
    const later = { id: 3, status: 'OPEN' as const, remainingSeats: 2, sessions: ['2099-02-03T14:00:00+09:00'] };
    detail = ok({ ...PROGRAM, schedules: [...PROGRAM.schedules, later] });
    await open('/programs/12');
    expect(await screen.findAllByRole('radio')).toHaveLength(2);
    await fireEvent.press(screen.getByRole('button', { name: '2월, 일정 1개' }));
    expect(screen.getAllByRole('radio')).toHaveLength(1);
    expect(screen.getByText('2자리 남음')).toBeTruthy();
  });

  it('난이도를 누르면 그 조건만 건 목록으로 간다', async () => {
    await open('/programs/12');
    await fireEvent.press(await screen.findByRole('link', { name: '초급' }));
    await waitFor(() => expect(searches().at(-1)?.searchParams.getAll('level')).toEqual(['BEGINNER']));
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
