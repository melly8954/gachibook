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
