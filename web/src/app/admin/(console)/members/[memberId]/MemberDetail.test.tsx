import { focusManager, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { ToastProvider } from '@/components/feedback/Toast';
import { createQueryClient } from '@/lib/api/queryClient';
import { AreaProvider } from '@/lib/area/AreaProvider';

import { MemberDetail } from './MemberDetail';

vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/admin/members/7',
  useSearchParams: () => new URLSearchParams(),
}));

const MEMBER = {
  memberId: 7,
  name: '김가치',
  email: 'gachi@example.com',
  phone: '01012345678',
  joinedAt: '2026-12-01T00:00:00Z',
  status: 'ACTIVE',
  withdrawnAt: null,
  deletionScheduledAt: null,
  hostState: 'NONE',
  hostRecorded: false,
  consents: [],
};
let sent: string[];

beforeEach(() => {
  sent = [];
  vi.stubGlobal('ResizeObserver', class { observe() {} disconnect() {} });
  vi.stubGlobal('fetch', async (path: string) => {
    sent.push(path);
    const data = path.includes('/bookings')
      ? { items: [], page: 1, size: 10, totalElements: 0, totalPages: 0 }
      : MEMBER;
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
});
afterEach(() => {
  cleanup();
  focusManager.setFocused(undefined);
  vi.unstubAllGlobals();
});

// 012 research R8: 부를 때마다 접근 기록이 남음
it('열면 기록이 남는다고 알리고, 창으로 돌아와도 다시 부르지 않는다', async () => {
  render(
    <QueryClientProvider client={createQueryClient(() => undefined)}>
      <AreaProvider area="admin">
        <ToastProvider>
          <MemberDetail id="7" />
        </ToastProvider>
      </AreaProvider>
    </QueryClientProvider>,
  );
  expect(await screen.findByText('이 화면을 열 때마다 개인정보를 본 기록이 남습니다.')).toBeTruthy();
  await screen.findByText('예약한 적이 없습니다.');
  const before = sent.length;

  await act(async () => {
    focusManager.setFocused(false);
    focusManager.setFocused(true);
    await new Promise((resolve) => setTimeout(resolve, 50));
  });

  expect(sent).toHaveLength(before);
});
