import { cleanup, screen } from '@testing-library/react';
import { afterEach, expect, it } from 'vitest';

import DashboardPage from '@/app/admin/(console)/page';
import { renderInArea } from '@/lib/testing';

import { adminMenu } from './AdminMenu';

afterEach(cleanup);

const labels = (...args: Parameters<typeof adminMenu>) =>
  adminMenu(...args).map(({ label, items }) => [label, items.map((item) => item.label)]);

it('백오피스는 입점 신청, 호스트, 회원, 프로그램, 예약 순서로 보인다', () => {
  expect(labels(['BACKOFFICE'])).toEqual([
    [undefined, ['대시보드']],
    ['백오피스', ['입점 신청', '호스트', '회원', '프로그램', '예약']],
  ]);
});

// 002 FR-003
it('콘텐츠 담당에게는 백오피스가 없고 대시보드는 있다', () => {
  const [dashboard, ...groups] = labels(['CMS']);
  expect(dashboard).toEqual([undefined, ['대시보드']]);
  expect(groups.map(([label]) => label)).toEqual(['CMS']);
});

// 012 FR-010
it('운영 기록은 최고 관리자에게만 운영자 계정 다음에 보인다', () => {
  expect(labels(['BACKOFFICE', 'CMS', 'SYSTEM']).at(-1)).toEqual(['시스템', ['운영자 계정', '운영 기록']]);
  expect(labels(['BACKOFFICE', 'CMS']).flatMap(([, items]) => items)).not.toContain('운영 기록');
});

// 011 FR-002
it('대시보드는 지표 없이 자리만 있다', () => {
  renderInArea('admin', <DashboardPage />);
  expect(screen.getByRole('heading', { name: '대시보드' })).toBeTruthy();
  expect(screen.getByText('표시할 지표가 없습니다.')).toBeTruthy();
});
