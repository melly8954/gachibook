import { cleanup, screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

import { renderInArea } from '@/lib/testing';

import { Forbidden } from './Forbidden';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), back: vi.fn() }), usePathname: () => '/' }));

afterEach(cleanup);

const applicationLink = () => screen.queryByRole('link', { name: '입점 신청 상태 보기' });

it('호스트 센터에서는 입점 신청 상태를 보러 갈 수 있다', () => {
  renderInArea('host', <Forbidden />);
  expect(applicationLink()?.getAttribute('href')).toBe('/me/host-application');
});

it.each(['customer', 'admin'] as const)('%s 화면에는 입점 신청 링크가 없다', (area) => {
  renderInArea(area, <Forbidden />);
  expect(screen.getByRole('heading')).toBeTruthy();
  expect(applicationLink()).toBeNull();
});
