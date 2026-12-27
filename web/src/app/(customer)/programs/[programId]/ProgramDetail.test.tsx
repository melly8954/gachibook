import type { components } from '@gachibook/api-types';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

import { ToastProvider } from '@/components/feedback/Toast';
import { AreaProvider } from '@/lib/area/AreaProvider';

import { ProgramDetail } from './ProgramDetail';

vi.mock('next/navigation', () => ({ usePathname: () => '/programs/12', useRouter: () => ({}) }));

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
  inclusions: '흙, 유약',
  materials: null,
  place: { roadAddress: '서울특별시 마포구 와우산로 94', detailAddress: '2층', regionName: '마포구' },
  host: { activityName: '흙과손', intro: '도자기 공방이에요.', profileImageUrl: null },
  schedules: [{ id: 41, status: 'OPEN', remainingSeats: 3, sessions: ['2099-01-04T14:00:00+09:00'] }],
};

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function open(status: number, answer: { data?: unknown; error?: object }) {
  vi.stubGlobal('fetch', async (path: string) =>
    path === '/api/programs/12'
      ? new Response(JSON.stringify({ success: status === 200, data: null, error: null, ...answer }), { status })
      : new Response(JSON.stringify({ success: true, data: { items: [PROGRAM.category] }, error: null })),
  );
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
  expect(screen.getByRole('link', { name: '예약하기' }).getAttribute('href')).toBe('/programs/12/book?scheduleId=41');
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
