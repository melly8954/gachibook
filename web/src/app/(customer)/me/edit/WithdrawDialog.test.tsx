import { cleanup, fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog, stubServer } from '@/lib/testing';

import { WithdrawDialog } from './WithdrawDialog';

vi.mock('next/navigation', () => ({ useRouter: () => ({ replace: vi.fn() }), usePathname: () => '/me/edit' }));

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it('006: 공개 프로그램이 있어 탈퇴할 수 없으면 할 일과 프로그램 목록 링크를 보인다', async () => {
  stubServer(
    { data: { deletionScheduledAt: '2027-01-01T03:00:00Z' } },
    { status: 422, error: { code: 'MEMBER_WITHDRAWAL_BLOCKED', details: { reasons: ['PUBLIC_PROGRAM'] } } },
  );
  const onClose = vi.fn();
  const onWithdrawn = vi.fn();
  renderInArea('customer', <WithdrawDialog onClose={onClose} onWithdrawn={onWithdrawn} />);
  fireEvent.change(await screen.findByRole('textbox'), { target: { value: '탈퇴하겠습니다' } });
  fireEvent.click(screen.getByRole('button', { name: '회원 탈퇴' }));

  expect(await screen.findByText(/먼저 비공개로 바꿔 주세요/)).toBeTruthy();
  expect(screen.getByRole('link', { name: '프로그램 목록 보기' }).getAttribute('href')).toBe('/host/programs');
  expect(screen.queryByRole('button', { name: '회원 탈퇴' })).toBeNull();
  expect(onWithdrawn).not.toHaveBeenCalled();
  fireEvent.click(screen.getByRole('button', { name: '닫기' }));
  expect(onClose).toHaveBeenCalledOnce();
});

it('008: 활성 예약 때문에 탈퇴할 수 없으면 이유마다 갈 곳을 보인다', async () => {
  const reasons = ['ACTIVE_BOOKING', 'HOST_ACTIVE_BOOKING'];
  stubServer(
    { data: { deletionScheduledAt: '2027-01-01T03:00:00Z' } },
    { status: 422, error: { code: 'MEMBER_WITHDRAWAL_BLOCKED', details: { reasons } } },
  );
  renderInArea('customer', <WithdrawDialog onClose={vi.fn()} onWithdrawn={vi.fn()} />);
  fireEvent.change(await screen.findByRole('textbox'), { target: { value: '탈퇴하겠습니다' } });
  fireEvent.click(screen.getByRole('button', { name: '회원 탈퇴' }));

  expect((await screen.findByRole('link', { name: '내 예약 보기' })).getAttribute('href')).toBe('/bookings');
  expect(screen.getByRole('link', { name: '호스트 센터로 가기' }).getAttribute('href')).toBe('/host');
  expect(screen.queryByText(/공개 중인 프로그램/)).toBeNull();
});
