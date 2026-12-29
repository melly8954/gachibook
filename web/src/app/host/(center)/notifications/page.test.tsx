import { cleanup, fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

import Page from './page';

vi.mock('next/navigation', () => ({
  useRouter: () => ({ replace: vi.fn() }),
  usePathname: () => '/host/notifications',
  useSearchParams: () => new URLSearchParams(),
}));

const item = (id: number) => ({
  id,
  kind: 'BOOKING_REQUESTED',
  message: `예약 신청 ${id}`,
  detail: null,
  targetPath: `/host/bookings/${id}`,
  read: true,
  createdAt: '2026-12-27T10:12:00+09:00',
});

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it('손님 알림함처럼 더보기로 이어 보고, 누르면 창에서 호스트 센터의 화면으로 간다', async () => {
  const sent = stubServer(
    { data: { items: [item(2)], nextCursor: 'next', totalElements: 2 } },
    { data: { items: [item(1)], nextCursor: null, totalElements: 2 } },
  );
  renderInHostCenter(<Page />);
  expect(await screen.findByText('2건 · 최신순')).toBeTruthy();
  fireEvent.click(screen.getByRole('button', { name: '더보기' }));
  fireEvent.click(await screen.findByRole('button', { name: /예약 신청 1/ }));
  expect(sent.map(({ path }) => path)).toEqual([
    '/api/host/notifications?unread=false',
    '/api/host/notifications?unread=false&cursor=next',
  ]);
  expect(screen.getByRole('link', { name: '자세히 보기' }).getAttribute('href')).toBe('/host/bookings/1');
  expect(screen.getByText('90일이 지난 알림은 사라져요.')).toBeTruthy();
});
