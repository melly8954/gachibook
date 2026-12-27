import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea } from '@/lib/testing';

import Page from './page';

type Recommendation = components['schemas']['Recommendation'];

vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/admin/recommended-programs',
}));

const item = (id: number, status: Recommendation['status'], version = 0): Recommendation => ({
  id,
  program: { id: id * 10, title: `프로그램 ${id}`, hostActivityName: status === 'DELETED' ? null : '흙과손' },
  startsAt: '2026-12-15T00:00:00Z',
  endsAt: '2027-01-15T00:00:00Z',
  status,
  version,
});

let items: Recommendation[];
let duplicated: boolean;
let sent: { method: string; path: string; body: unknown }[];

beforeEach(() => {
  items = [item(1, 'LIVE', 2), item(2, 'NO_SCHEDULE'), item(3, 'DELETED')];
  duplicated = false;
  sent = [];
  // jsdom에 없음
  vi.stubGlobal('ResizeObserver', class { observe() {} disconnect() {} });
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    const method = init.method ?? 'GET';
    let data: unknown = { items };
    if (path.startsWith('/api/admin/program-options')) {
      data = { items: [{ id: 40, title: '프로그램 4', hostActivityName: '나무결', visible: true }] };
    } else if (method !== 'GET') {
      sent.push({ method, path, body: init.body ? JSON.parse(String(init.body)) : undefined });
      if (duplicated) {
        const error = { code: 'RECOMMENDATION_DUPLICATED', message: '이미 추천한 프로그램입니다.', fieldErrors: null, details: null, traceId: '' };
        return new Response(JSON.stringify({ success: false, data: null, error }), { status: 422 });
      }
    }
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const open = async () => {
  renderInArea('admin', <Page />);
  await screen.findByRole('table');
};
const rowOf = (title: string) => within(screen.getByText(title).closest('tr')!);
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const fill = (name: RegExp, value: string) => fireEvent.change(screen.getByLabelText(name), { target: { value } });

async function add() {
  click('프로그램 추가');
  fireEvent.click(await screen.findByRole('button', { name: /프로그램 4/ }));
  fill(/^노출 시작/, '2027-01-01T00:00');
  fill(/^노출 끝/, '2027-02-01T00:00');
  click('저장');
}

it('줄마다 홈에 보이는지와 안 보이는 이유를 보인다', async () => {
  await open();
  expect(rowOf('프로그램 1').getByText('노출 중')).toBeTruthy();
  expect(rowOf('프로그램 2').getByText('예약 가능한 일정 없음')).toBeTruthy();
  expect(rowOf('프로그램 3').getByText('삭제된 프로그램')).toBeTruthy();
});

it('찾은 프로그램을 기간과 함께 추가하고 전체를 다시 받는다', async () => {
  await open();
  items = [...items, item(4, 'OVER_LIMIT')];
  await add();
  expect(await screen.findByText('앞에 6개가 있어 안 보임')).toBeTruthy();
  expect(sent).toEqual([
    {
      method: 'POST',
      path: '/api/admin/recommended-programs',
      body: { programId: 40, startsAt: '2027-01-01T00:00:00+09:00', endsAt: '2027-02-01T00:00:00+09:00' },
    },
  ]);
});

it('이미 추천한 프로그램이면 그 칸에 알리고 입력을 남긴다', async () => {
  duplicated = true;
  await open();
  await add();
  expect(await screen.findByText('이미 추천한 프로그램입니다.')).toBeTruthy();
  expect(screen.getByLabelText<HTMLInputElement>(/^노출 끝/).value).toBe('2027-02-01T00:00');
});

it('빼기는 확인 창 없이 처리하고 전체를 다시 받는다', async () => {
  await open();
  items = items.slice(1);
  fireEvent.click(rowOf('프로그램 1').getByRole('button', { name: '빼기' }));
  await waitFor(() => expect(screen.queryByText('프로그램 1')).toBeNull());
  expect(sent).toEqual([{ method: 'DELETE', path: '/api/admin/recommended-programs/1?version=2', body: undefined }]);
});

it('행 자리에서 기간을 고친다', async () => {
  await open();
  fireEvent.click(rowOf('프로그램 1').getByRole('button', { name: '수정' }));
  expect(screen.getByLabelText<HTMLInputElement>(/^노출 시작/).value).toBe('2026-12-15T09:00');
  fill(/^노출 끝/, '2027-03-01T00:00');
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0]).toMatchObject({ method: 'PUT', path: '/api/admin/recommended-programs/1', body: { endsAt: '2027-03-01T00:00:00+09:00', version: 2 } });
});
