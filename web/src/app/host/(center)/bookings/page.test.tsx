import type { components } from '@gachibook/api-types';
import { act, cleanup, configure, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter, stubDialog } from '@/lib/testing';

import Page from './page';

type Item = components['schemas']['HostBookingItem'];

// 실제 useSearchParams처럼 pushState로 바꾼 주소를 따라감
vi.mock('next/navigation', async () => {
  const { useSyncExternalStore } = await import('react');
  const subscribe = (onChange: () => void) => {
    window.addEventListener('test-url', onChange);
    return () => window.removeEventListener('test-url', onChange);
  };
  return {
    useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
    usePathname: () => '/host/bookings',
    useSearchParams: () => new URLSearchParams(useSyncExternalStore(subscribe, () => window.location.search)),
  };
});
const pushState = window.history.pushState;

const booking = (id: number, changes: Partial<Item> = {}): Item => ({
  id,
  bookingNumber: `B-261227-000${id}`,
  programTitle: '주말 도자기 원데이 클래스',
  firstSessionStartAt: '2027-01-09T05:00:00Z',
  sessionCount: 1,
  guestName: '김가치',
  guestPhone: '01012345678',
  people: 2,
  status: 'REQUESTED',
  requestedAt: '2026-12-27T06:20:00Z',
  rejectDueAt: '2026-12-29T06:20:00Z',
  rejectDueSoon: false,
  confirmable: true,
  availableActions: ['CONFIRM', 'REJECT', 'CANCEL'],
  ...changes,
});

let items: Item[];
let pendingCount: number;
let result: components['schemas']['BulkConfirmResult'];
let calls: { method: string; url: URL; body: unknown }[];

const answer = (url: URL) => {
  switch (url.pathname) {
    case '/api/host/bookings':
      return { items, page: Number(url.searchParams.get('page')), size: 10, totalElements: 12, totalPages: 2 };
    case '/api/host/bookings/pending-count':
      return { count: pendingCount };
    case '/api/host/bookings/confirmations':
      return result;
    default:
      return {
        programs: [
          { id: 5, title: '주말 도자기 원데이 클래스', deleted: false },
          { id: 6, title: '옛 클래스', deleted: true },
        ],
        schedules:
          url.searchParams.get('programId') === '5'
            ? [{ id: 33, firstSessionStartAt: '2027-01-09T05:00:00Z', sessionCount: 1, cancelled: false }]
            : [],
      };
  }
};

configure({ asyncUtilTimeout: 4000 });

beforeEach(() => {
  stubDialog();
  items = [booking(1), booking(2), booking(3, { status: 'CONFIRMED', confirmable: false, rejectDueAt: null })];
  pendingCount = 2;
  result = { confirmedCount: 2, skippedCount: 0 };
  calls = [];
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    const url = new URL(path, 'http://localhost');
    calls.push({ method: init.method ?? 'GET', url, body: init.body ? JSON.parse(String(init.body)) : undefined });
    return new Response(JSON.stringify({ success: true, data: answer(url), error: null }));
  });
  window.history.pushState = (...args) => {
    pushState.apply(window.history, args);
    window.dispatchEvent(new Event('test-url'));
  };
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  window.history.pushState = pushState;
});

async function open(search = '') {
  pushState.call(window.history, null, '', `/host/bookings${search}`);
  renderInHostCenter(<Page />);
  await screen.findByRole('table');
}
const listCalls = () => calls.filter(({ method, url }) => method === 'GET' && url.pathname === '/api/host/bookings');
const lastQuery = () => listCalls().at(-1)!.url.searchParams;
const check = (name: string) => fireEvent.click(screen.getByRole('checkbox', { name }));
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));

it('처리 대기가 있으면 신청됨을 첫 회차 가까운 순으로 연다', async () => {
  await open();
  expect(lastQuery().get('status')).toBe('REQUESTED');
  expect(lastQuery().get('sort')).toBe('firstSessionStartAt,asc');
  expect(screen.getByRole('button', { name: '상태: 확정 대기 해제' })).toBeTruthy();
  expect(screen.queryByRole('button', { name: '조건 초기화' })).toBeNull();
  expect(screen.getByText('처리 대기 2건')).toBeTruthy();
});

it('처리 대기가 없으면 전체를 연다', async () => {
  pendingCount = 0;
  await open();
  expect(lastQuery().has('status')).toBe(false);
  expect(screen.queryByRole('button', { name: /^상태:/ })).toBeNull();
  expect(screen.queryByText(/^처리 대기/)).toBeNull();
});

it('상태 조건을 해제하면 주소에 ALL을 넣고 API에는 상태를 보내지 않으며, 초기화하면 처음 모습으로 돌아간다', async () => {
  await open();
  click('상태: 확정 대기 해제');
  await waitFor(() => expect(lastQuery().has('status')).toBe(false));
  expect(window.location.search).toBe('?status=ALL');
  click('조건 초기화');
  await waitFor(() => expect(screen.getByRole('button', { name: '상태: 확정 대기 해제' })).toBeTruthy());
  expect(window.location.search).toBe('');
});

it('확정할 수 있는 예약만 고르고, 고른 것이 없으면 확정할 수 없다', async () => {
  await open('?status=ALL');
  expect(screen.getAllByRole('checkbox')).toHaveLength(3);
  expect(screen.queryByRole('checkbox', { name: 'B-261227-0003 선택' })).toBeNull();
  expect(screen.getByRole<HTMLButtonElement>('button', { name: '선택한 예약 확정' }).disabled).toBe(true);
  check('이 페이지 모두 선택');
  expect(screen.getByRole<HTMLButtonElement>('button', { name: '선택한 2건 확정' }).disabled).toBe(false);
  check('B-261227-0001 선택');
  expect(screen.getByRole('button', { name: '선택한 1건 확정' })).toBeTruthy();
});

it('페이지나 조건을 바꾸면 고른 것이 풀린다', async () => {
  await open();
  check('B-261227-0001 선택');
  click('2쪽');
  await waitFor(() => expect(lastQuery().get('page')).toBe('2'));
  expect(screen.getByRole('button', { name: '선택한 예약 확정' })).toBeTruthy();
  await waitFor(() => expect(document.querySelector('[aria-busy="true"]')).toBeNull());
  check('B-261227-0001 선택');
  click('상태: 확정 대기 해제');
  expect(await screen.findByRole('button', { name: '선택한 예약 확정' })).toBeTruthy();
});

it('여러 건을 확정하면 확정한 수와 제외한 수를 알리고 목록과 대기 건수를 다시 읽는다', async () => {
  result = { confirmedCount: 1, skippedCount: 1 };
  await open();
  check('이 페이지 모두 선택');
  const before = listCalls().length;
  pendingCount = 1;
  click('선택한 2건 확정');
  expect(await screen.findByText('1건을 확정했어요. 1건은 처리할 수 없어 제외했어요.')).toBeTruthy();
  expect(calls.find(({ method }) => method === 'POST')).toMatchObject({ body: { bookingIds: [1, 2] } });
  await waitFor(() => expect(listCalls().length).toBeGreaterThan(before));
  expect(await screen.findByText('처리 대기 1건')).toBeTruthy();
  expect(await screen.findByRole('button', { name: '선택한 예약 확정' })).toBeTruthy();
});

it('기한 임박, 여러 회차, 탈퇴한 회원을 보인다', async () => {
  items = [booking(1, { rejectDueSoon: true, sessionCount: 4 }), booking(2, { guestName: null, guestPhone: null })];
  await open();
  const [, first, second] = screen.getAllByRole('row');
  expect(first.textContent).toContain('기한 임박');
  expect(first.textContent).toContain('2027-01-09 14:00 외 3회');
  expect(first.textContent).toContain('010-1234-5678');
  expect(second.textContent).toContain('탈퇴한 회원');
  expect(first.textContent).toContain('12-29 15:20까지 (기한 임박)');
  expect(second.textContent).toContain('12-29 15:20까지');
  expect(second.textContent).not.toContain('기한 임박');
  expect(screen.getByRole('link', { name: 'B-261227-0001' }).getAttribute('href')).toBe('/host/bookings/1');
});

it('프로그램을 고르면 그 프로그램의 일정을 고를 수 있고, 프로그램 조건을 해제하면 일정 조건도 풀린다', async () => {
  await open('?status=ALL&programId=5&scheduleId=33');
  expect(await screen.findByRole('button', { name: '일정: 2027-01-09 14:00 해제' })).toBeTruthy();
  expect(screen.getByLabelText<HTMLSelectElement>('일정').value).toBe('33');
  expect(screen.getByRole('option', { name: '옛 클래스 (삭제됨)' })).toBeTruthy();
  fireEvent.change(screen.getByRole('combobox', { name: '프로그램' }), { target: { value: '6' } });
  await waitFor(() => expect(screen.queryByRole('option', { name: '2027-01-09 14:00' })).toBeNull());
  await act(async () => click('프로그램: 옛 클래스 (삭제됨) 해제'));
  await waitFor(() => expect(lastQuery().has('scheduleId')).toBe(false));
  expect(lastQuery().has('programId')).toBe(false);
});

it('기간은 고른 기준과 함께 보내고, 기간이 없으면 기준을 보내지 않는다', async () => {
  await open('?status=ALL');
  expect(lastQuery().has('dateBasis')).toBe(false);
  fireEvent.change(screen.getByLabelText('기간 기준'), { target: { value: 'REQUESTED' } });
  click('직접 지정');
  fireEvent.change(screen.getByLabelText('시작일'), { target: { value: '2026-12-20' } });
  await waitFor(() => expect(lastQuery().get('from')).toBe('2026-12-20'));
  expect(lastQuery().get('dateBasis')).toBe('REQUESTED');
  click(`${screen.getByLabelText<HTMLSelectElement>('기간 기준').selectedOptions[0].textContent}: 2026-12-20 ~ 해제`);
  await waitFor(() => expect(lastQuery().has('from')).toBe(false));
  expect(lastQuery().has('dateBasis')).toBe(false);
});

it('행의 더 보기에서 지금 할 수 있는 처리만 하고, 거절은 사유를 받는다', async () => {
  items = [booking(1), booking(2, { status: 'COMPLETED', confirmable: false, availableActions: [] })];
  await open();
  const [, first, second] = screen.getAllByRole('row');
  const menu = (row: HTMLElement) =>
    within(row)
      .getAllByRole('button', { hidden: true })
      .map(({ textContent }) => textContent)
      .filter(Boolean);
  expect(menu(first)).toEqual(['상세 보기', '확정', '거절', '호스트 취소']);
  expect(menu(second)).toEqual(['상세 보기']);
  fireEvent.click(within(first).getByRole('button', { name: '거절', hidden: true }));
  expect(calls.some(({ method }) => method === 'POST')).toBe(false);
  fireEvent.change(await screen.findByLabelText(/거절 사유/), { target: { value: '단체 예약이에요.' } });
  fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: '예약 거절' }));
  await waitFor(() =>
    expect(calls.find(({ method }) => method === 'POST')).toMatchObject({ body: { reason: '단체 예약이에요.' } }),
  );
});
