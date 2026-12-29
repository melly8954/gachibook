import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { MemberOnly } from '@/components/member/MemberOnly';
import { LogoutProvider } from '@/components/member/LogoutProvider';
import { renderInArea, stubDialog } from '@/lib/testing';

import { AccountMenu } from './AccountMenu';

const replace = vi.fn();
const router = { push: vi.fn(), replace };
let pathname: string;
let member: object | null;

vi.mock('next/navigation', () => ({
  useRouter: () => router,
  usePathname: () => pathname,
  useSearchParams: () => new URLSearchParams(window.location.search),
}));

beforeEach(() => {
  stubDialog();
  replace.mockClear();
  pathname = '/programs';
  window.history.replaceState(null, '', '/programs?level=INTRO');
  member = { id: 1, name: '김가치', email: 'guest@gachibook.example', phone: '01012345678', host: false };
  vi.stubGlobal('fetch', async (path: string) => {
    if (path === '/api/auth/logout') {
      member = null;
    }
    const error = { code: 'UNAUTHENTICATED', message: '', fieldErrors: null, details: null, traceId: '' };
    const isLoggedOut = path !== '/api/auth/logout' && !member;
    return new Response(
      JSON.stringify(isLoggedOut ? { success: false, data: null, error } : { success: true, data: member, error: null }),
      { status: isLoggedOut ? 401 : 200 },
    );
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const open = (screenContent?: React.ReactNode) =>
  renderInArea(
    'customer',
    <LogoutProvider>
      <AccountMenu />
      {screenContent}
    </LogoutProvider>,
  );
const href = (name: string) => screen.getByRole('link', { name }).getAttribute('href');

it('로그인 전에는 설정, 로그인, 회원가입을 두고 보던 화면으로 돌아오게 한다', async () => {
  member = null;
  open();
  await screen.findByRole('link', { name: '로그인' });
  expect(href('로그인')).toBe('/login?next=%2Fprograms%3Flevel%3DINTRO');
  expect(href('회원가입')).toBe('/signup?next=%2Fprograms%3Flevel%3DINTRO');
  expect(href('설정')).toBe('/settings');
  expect(screen.queryByRole('link', { name: '알림함' })).toBeNull();
});

it('로그인한 뒤에는 이름을 눌러 메뉴를 펼치고 Esc로 닫는다', async () => {
  open();
  const button = await screen.findByRole('button', { name: '김가치 님의 메뉴' });
  expect(screen.queryByRole('link', { name: '내 예약' })).toBeNull();
  fireEvent.click(button);
  expect(href('내 예약')).toBe('/bookings');
  expect(href('내 정보')).toBe('/me');
  expect(href('호스트 입점 신청')).toBe('/me/host-application');
  fireEvent.keyDown(screen.getByRole('link', { name: '내 예약' }), { key: 'Escape' });
  expect(screen.queryByRole('link', { name: '내 예약' })).toBeNull();
  expect(document.activeElement).toBe(button);
});

it('호스트에게는 입점 신청 대신 호스트 센터를 둔다', async () => {
  member = { ...member, host: true };
  open();
  fireEvent.click(await screen.findByRole('button', { name: '김가치 님의 메뉴' }));
  expect(href('호스트 센터')).toBe('/host');
  expect(screen.queryByRole('link', { name: '호스트 입점 신청' })).toBeNull();
});

it('회원만 여는 화면에서 로그아웃해도 로그인 화면이 아니라 홈으로 간다', async () => {
  pathname = '/bookings';
  open(<MemberOnly>{() => '내 예약 내용'}</MemberOnly>);
  await screen.findByText('내 예약 내용');
  fireEvent.click(screen.getByRole('button', { name: '김가치 님의 메뉴' }));
  fireEvent.click(screen.getByRole('button', { name: '로그아웃' }));
  fireEvent.click(screen.getAllByRole('button', { name: '로그아웃' }).at(-1)!);
  await waitFor(() => expect(replace).toHaveBeenCalled());
  await screen.findByRole('link', { name: '로그인' });
  expect(replace.mock.calls).toEqual([['/']]);
});
