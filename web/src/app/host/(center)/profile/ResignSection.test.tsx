import { cleanup, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

import { ResignSection } from './ResignSection';

vi.mock('next/navigation', () => ({ useRouter: () => ({ replace: vi.fn() }), usePathname: () => '/host/profile' }));

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

it.each([
  ['PUBLIC_PROGRAM', '/host/programs'],
  ['SUSPENDED', undefined],
  ['HOST_ACTIVE_BOOKING', undefined],
])('그만둘 수 없는 이유가 %s이면 프로그램 목록 링크는 %s이다', async (reason, href) => {
  stubServer({ data: { blockedReasons: [reason] } });
  renderInHostCenter(<ResignSection />);
  expect((await screen.findByRole<HTMLButtonElement>('button', { name: '호스트 그만두기' })).disabled).toBe(true);
  expect(screen.queryByRole('link', { name: '프로그램 목록 보기' })?.getAttribute('href')).toBe(href);
});
