import type { components } from '@gachibook/api-types';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { ToastProvider } from '@/components/feedback/Toast';
import { AreaProvider } from '@/lib/area/AreaProvider';

import { ProgramDetail } from './ProgramDetail';

vi.mock('next/navigation', () => ({ usePathname: () => '/programs/12', useRouter: () => ({}) }));

/** 카드의 맨 아래가 상단 메뉴 위로 벗어났는지를 알린다 */
let scrollPast: (isPast: boolean) => void;

beforeEach(() => {
  vi.stubGlobal('matchMedia', () => ({ matches: true }));
  // 링크도 화면에 들어왔는지를 지켜보므로 모두에게 알림
  const watchers: ((entries: object[]) => void)[] = [];
  scrollPast = (isPast) => {
    act(() => watchers.forEach((notify) => notify([{ isIntersecting: !isPast }])));
  };
  vi.stubGlobal('IntersectionObserver', class {
    constructor(notify: (entries: object[]) => void) {
      watchers.push(notify);
    }
    observe() {}
    unobserve() {}
    disconnect() {}
  });
});

const PROGRAM: components['schemas']['ProgramView'] = {
  id: 12,
  title: '4주 도자기 정규반',
  intro: '컵과 접시를 만들어요.',
  images: [{ url: '/a.jpg', width: 1600, height: 1200 }],
  previewImageUrl: '/a-800.jpg',
  category: { id: 1, name: '공예', icon: 'AMPHORA' },
  type: 'COURSE',
  level: 'BEGINNER',
  durationMinutes: 150,
  price: 180000,
  confirmMode: 'APPROVAL',
  maxPartySize: 4,
  inclusions: '흙, 유약',
  materials: null,
  place: { roadAddress: '서울특별시 마포구 와우산로 94', detailAddress: '2층', regionName: '마포구' },
  host: {
    id: 7,
    activityName: '흙과손',
    intro: '도자기 공방이에요.',
    profileImageUrl: null,
    activeSince: '2026-12',
    spaceImageUrls: ['/space.jpg'],
  },
  schedules: [{ id: 41, status: 'OPEN', remainingSeats: 3, sessions: ['2099-01-05T14:00:00+09:00', '2099-01-12T14:00:00+09:00'] }],
};

const card = (id: number): components['schemas']['ProgramCard'] => ({
  id,
  title: `프로그램 ${id}`,
  hostActivityName: '흙과손',
  coverImageUrl: '/a-800.jpg',
  category: PROGRAM.category,
  regionName: '마포구',
  level: 'INTRO',
  durationMinutes: 60,
  price: 0,
  schedule: { firstStartAt: '2099-01-04T14:00:00+09:00', status: 'OPEN', remainingSeats: 3 },
  otherScheduleCount: 0,
  badges: [],
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function open(status: number, answer: { data?: unknown; error?: object }, hostPrograms?: number[]) {
  vi.stubGlobal('fetch', async (path: string) => {
    if (path === '/api/programs/12') {
      return new Response(JSON.stringify({ success: status === 200, data: null, error: null, ...answer }), { status });
    }
    if (path === '/api/programs?hostId=7') {
      return hostPrograms
        ? new Response(
            JSON.stringify({
              success: true,
              data: { items: hostPrograms.map(card), nextCursor: null, totalElements: hostPrograms.length },
              error: null,
            }),
          )
        : new Response(JSON.stringify({ success: false, data: null, ...failure('INTERNAL_ERROR') }), { status: 500 });
    }
    return new Response(JSON.stringify({ success: true, data: { items: [PROGRAM.category] }, error: null }));
  });
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AreaProvider area="customer">
        <ToastProvider>
          <ProgramDetail programId="12" />
        </ToastProvider>
      </AreaProvider>
    </QueryClientProvider>,
  );
}

const failure = (code: string, details: unknown = null) => ({
  error: { code, message: '', fieldErrors: null, details, traceId: '' },
});

it('표시 항목을 보이고 일정을 고를 수 있다. 적지 않은 준비물은 두지 않는다', async () => {
  open(200, { data: PROGRAM });
  expect(await screen.findByRole('heading', { name: PROGRAM.title, level: 1 })).toBeTruthy();
  for (const text of ['공예', '초급', '과정형', '회차당 2시간 30분', '호스트 승인 후 확정', '서울특별시 마포구 와우산로 94, 2층', '도자기 공방이에요.', '흙, 유약']) {
    expect(screen.getByText(text)).toBeTruthy();
  }
  expect(screen.queryByRole('heading', { name: '준비물' })).toBeNull();
  // 008: 일정을 고르기 전에는 예약하러 갈 수 없음
  expect(screen.getByRole<HTMLButtonElement>('button', { name: '예약하기' }).disabled).toBe(true);
  const schedule = screen.getByRole<HTMLInputElement>('radio');
  fireEvent.click(schedule);
  expect(schedule.checked).toBe(true);
  expect(screen.getByRole('link', { name: '예약하기' }).getAttribute('href')).toBe('/programs/12/book?scheduleId=41&people=1');
});

it('일정을 고르면 모든 회차의 날짜를 보이고, 남은 자리까지 인원을 골라 신청 화면으로 넘긴다', async () => {
  open(200, { data: PROGRAM });
  const more = await screen.findByRole<HTMLButtonElement>('button', { name: '한 명 더하기' });
  expect(more.disabled).toBe(true);
  expect(screen.queryByRole('heading', { name: '회차 날짜' })).toBeNull();
  fireEvent.click(screen.getByRole('radio'));
  expect(screen.getByText('2회 모두 오후 2:00에 시작해요.')).toBeTruthy();
  expect(screen.getByText('12일 (월)')).toBeTruthy();
  // 1회 최대 4명이지만 3자리만 남음
  fireEvent.click(more);
  fireEvent.click(more);
  expect(more.disabled).toBe(true);
  expect(screen.getByText('540,000원')).toBeTruthy();
  expect(screen.getByRole('link', { name: '예약하기' }).getAttribute('href')).toBe(
    '/programs/12/book?scheduleId=41&people=3',
  );
});

it('카드가 위로 벗어나면 예약 줄을 고정하고, 고르지 않았으면 일정으로 돌려보낸다', async () => {
  Element.prototype.scrollIntoView = vi.fn();
  open(200, { data: PROGRAM });
  await screen.findByRole('radio');
  scrollPast(true);
  const bar = within(screen.getByRole('region', { name: '예약' }));
  fireEvent.click(bar.getByRole('button', { name: '일정 고르기' }));
  expect(document.activeElement).toBe(screen.getByRole('heading', { name: '일정 선택' }));
  fireEvent.click(screen.getByRole('radio'));
  expect(bar.getByRole('link', { name: '예약하기' })).toBeTruthy();
  expect(bar.getByText(/2회 · 매주 월요일 · .*까지 · 1명/)).toBeTruthy();
  scrollPast(false);
  expect(screen.queryByRole('region', { name: '예약' })).toBeNull();
});

it('카테고리, 난이도, 유형은 그 조건만 건 목록으로 간다', async () => {
  open(200, { data: PROGRAM });
  await screen.findByRole('radio');
  expect(['공예', '초급', '과정형'].map((name) => screen.getByRole('link', { name }).getAttribute('href'))).toEqual([
    '/programs?categoryId=1',
    '/programs?level=BEGINNER',
    '/programs?type=COURSE',
  ]);
});

it('호스트의 프로그램 수와 다른 프로그램을 가까운 순으로 4개까지 보인다', async () => {
  open(200, { data: PROGRAM }, [3, 12, 5, 6, 7, 8]);
  expect(await screen.findByText('프로그램 6개 · 2026년 12월부터 활동')).toBeTruthy();
  expect(screen.getByRole('link', { name: '프로그램 모두 보기' }).getAttribute('href')).toBe('/programs?hostId=7');
  const others = screen.getByRole('heading', { name: '이 호스트의 다른 프로그램' }).parentElement!;
  expect(within(others).getAllByRole('link').map((link) => link.getAttribute('href'))).toEqual(
    [3, 5, 6, 7].map((id) => `/programs/${id}`),
  );
  expect(screen.getByAltText('흙과손 공간 사진 1')).toBeTruthy();
});

it('호스트의 프로그램을 불러오지 못해도 소개는 보인다', async () => {
  open(200, { data: PROGRAM });
  expect(await screen.findByText('2026년 12월부터 활동')).toBeTruthy();
  expect(screen.queryByRole('link', { name: '프로그램 모두 보기' })).toBeNull();
  expect(screen.queryByRole('heading', { name: '이 호스트의 다른 프로그램' })).toBeNull();
});

it.each([
  [4, '/programs?categoryId=4'],
  [null, undefined],
])('볼 수 없으면 404라도 따로 안내하고, 카테고리가 %s이면 그에 맞는 버튼을 둔다', async (categoryId, href) => {
  open(404, failure('PROGRAM_UNAVAILABLE', { categoryId }));
  expect(await screen.findByRole('heading', { name: '지금은 볼 수 없는 프로그램이에요' })).toBeTruthy();
  expect(screen.getByRole('link', { name: '홈으로' })).toBeTruthy();
  expect(screen.queryByRole('link', { name: '같은 카테고리 보기' })?.getAttribute('href')).toBe(href);
});

it('없는 프로그램은 E-01이다', async () => {
  open(404, failure('NOT_FOUND'));
  expect(await screen.findByRole('heading', { name: '페이지를 찾을 수 없어요' })).toBeTruthy();
});
