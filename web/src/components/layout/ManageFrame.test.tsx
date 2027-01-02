import { cleanup, fireEvent, screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

import { adminMenu } from '@/components/admin/AdminMenu';
import { renderInArea } from '@/lib/testing';

import { ManageFrame } from './ManageFrame';

const location = vi.hoisted(() => ({ pathname: '/admin' }));
vi.mock('next/navigation', () => ({ usePathname: () => location.pathname }));
vi.mock('@/components/admin/HostReviewCount', () => ({ HostReviewCount: () => null }));

afterEach(cleanup);

function open(pathname: string) {
  location.pathname = pathname;
  renderInArea('admin', <ManageFrame menu={adminMenu(['BACKOFFICE', 'CMS'])}>본문</ManageFrame>);
}
const links = () => screen.getAllByRole('link').map(({ textContent }) => textContent);
const expanded = (name: string) => screen.getByRole('button', { name }).getAttribute('aria-expanded');

it('대시보드로 들어오면 묶음이 모두 닫혀 있고, 전체 열기와 전체 닫기로 한꺼번에 바꾼다', () => {
  open('/admin');
  expect(links()).toEqual(['대시보드']);
  fireEvent.click(screen.getByRole('button', { name: '전체 열기' }));
  expect([expanded('백오피스'), expanded('CMS')]).toEqual(['true', 'true']);
  fireEvent.click(screen.getByRole('button', { name: '전체 닫기' }));
  expect(links()).toEqual(['대시보드']);
});

it('묶음 안의 화면을 바로 열면 그 묶음만 열고 지금 자리를 보인다', () => {
  open('/admin/categories/3');
  expect([expanded('백오피스'), expanded('CMS')]).toEqual(['false', 'true']);
  expect(screen.getByRole('link', { name: '카테고리' }).getAttribute('aria-current')).toBe('page');
});
