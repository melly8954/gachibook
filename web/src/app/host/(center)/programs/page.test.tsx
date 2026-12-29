import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { useSyncExternalStore } from 'react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

import Page from './page';

const host = vi.hoisted(() => ({ suspension: null as object | null }));
vi.mock('@/components/host/HostCenter', () => ({ useMyHost: () => host }));
// 실제 useSearchParams처럼 pushState로 바꾼 주소를 따라감
const url = vi.hoisted(() => ({
  subscribe: (onChange: () => void) => {
    window.addEventListener('test-url', onChange);
    return () => window.removeEventListener('test-url', onChange);
  },
}));
const pushState = window.history.pushState;
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/host/programs',
  useSearchParams: () => new URLSearchParams(useSyncExternalStore(url.subscribe, () => window.location.search)),
}));

const PROGRAM = {
  id: 1,
  title: '도자기 클래스',
  coverImageUrl: null,
  type: 'SINGLE',
  status: 'PUBLIC',
  categoryHidden: false,
  upcomingScheduleCount: 2,
  pendingBookingCount: 0,
  price: 30000,
  confirmMode: 'APPROVAL',
  updatedAt: '2026-12-01T10:00:00+09:00',
  version: 5,
};
const page = (...items: object[]) => ({
  data: { items, page: 1, size: 20, totalElements: items.length, totalPages: 1 },
});
const RANGES = { data: { items: [{ id: 3, lowerBound: 0, upperBound: 30000 }] } };
const PRIVATE = { ...PROGRAM, status: 'PRIVATE' };

beforeEach(() => {
  host.suspension = null;
  stubDialog();
  pushState.call(window.history, null, '', '/host/programs');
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

const findSwitch = () => screen.findByRole<HTMLButtonElement>('switch', { name: '도자기 클래스 공개' });

it('공개 스위치를 끄면 확인한 뒤에만 비공개로 바꾸고 목록을 다시 읽는다', async () => {
  const sent = stubServer(page(PROGRAM), RANGES, {}, page(PRIVATE));
  renderInHostCenter(<Page />);
  fireEvent.click(await findSwitch());
  const dialog = screen.getByRole('dialog', { name: '프로그램을 비공개로 바꿀까요?' });
  expect(sent).toHaveLength(2);
  fireEvent.click(within(dialog).getByRole('button', { name: '비공개로 바꾸기' }));
  await waitFor(async () => expect((await findSwitch()).getAttribute('aria-checked')).toBe('false'));
  expect(sent[2]).toMatchObject({ method: 'POST', path: '/api/host/programs/1/unpublication' });
});

it('비공개 프로그램은 확인 창에서 결과를 알리고, 읽은 버전으로 공개한다', async () => {
  const program = { ...PRIVATE, upcomingScheduleCount: 0 };
  const sent = stubServer(page(program), RANGES, {}, page({ ...program, status: 'PUBLIC' }));
  renderInHostCenter(<Page />);
  fireEvent.click(await findSwitch());
  const dialog = screen.getByRole('dialog', { name: '프로그램을 공개할까요?' });
  expect(dialog.textContent).toContain('예약 가능한 일정이 없어요.');
  fireEvent.click(within(dialog).getByRole('button', { name: '공개하기' }));
  await waitFor(() => expect(sent).toHaveLength(4));
  expect(sent[2]).toMatchObject({ method: 'POST', path: '/api/host/programs/1/publication', body: { version: 5 } });
});

it.each([
  ['DRAFT', '작성 중'],
  ['OPERATOR_HIDDEN', '운영자 비공개'],
])('%s 상태에는 꺼지고 막힌 스위치와 상태를 보인다', async (status, label) => {
  stubServer(page({ ...PROGRAM, status }), RANGES);
  renderInHostCenter(<Page />);
  const row = (await screen.findByRole('link', { name: '도자기 클래스' })).closest('tr')!;
  expect(within(row).getByText(label)).toBeTruthy();
  const toggle = within(row).getByRole<HTMLButtonElement>('switch');
  expect([toggle.disabled, toggle.getAttribute('aria-checked')]).toEqual([true, 'false']);
});

it.each([
  ['PUBLIC', false],
  ['PRIVATE', true],
])('정지 중에 %s 프로그램의 스위치를 막는지: %s', async (status, disabled) => {
  host.suspension = {};
  stubServer(page({ ...PROGRAM, status }), RANGES);
  renderInHostCenter(<Page />);
  expect((await findSwitch()).disabled).toBe(disabled);
});

// 006 FR-011
it.each([
  ['PRIVATE', ['일정 관리', '수정', '복제', '삭제']],
  ['OPERATOR_HIDDEN', ['일정 관리', '수정', '삭제']],
])('%s 상태의 더 보기에는 %s만 있다', async (status, items) => {
  stubServer(page({ ...PROGRAM, status }), RANGES);
  renderInHostCenter(<Page />);
  const row = (await screen.findByRole('link', { name: '도자기 클래스' })).closest('tr')!;
  const names = within(row).getAllByRole('button', { hidden: true }).map(({ textContent }) => textContent);
  expect(names.filter(Boolean)).toEqual(items);
});

it('할 일이 있는 행에만 그 일을 하는 화면의 링크를 보인다', async () => {
  stubServer(page({ ...PROGRAM, pendingBookingCount: 2, upcomingScheduleCount: 0 }), RANGES);
  renderInHostCenter(<Page />);
  const pending = await screen.findByRole('link', { name: '신청 2건 처리하기' });
  expect(pending.getAttribute('href')).toBe('/host/bookings?programId=1&status=REQUESTED');
  expect(screen.getByRole('link', { name: '예약 가능한 일정 없음' }).getAttribute('href')).toBe('/host/programs/1/schedules');
});

it('조건은 누르는 즉시 적용하고, 한 조건에서 여러 값을 고른다', async () => {
  const replies = Array.from({ length: 6 }, () => page(PROGRAM));
  const sent = stubServer(page(PROGRAM), RANGES, ...replies);
  renderInHostCenter(<Page />);
  await findSwitch();
  const status = within(screen.getByRole('group', { name: '상태' }));
  fireEvent.click(status.getByRole('button', { name: '비공개' }));
  await waitFor(() => expect(sent.at(-1)!.path).toContain('status=PRIVATE'));
  fireEvent.click(status.getByRole('button', { name: '공개' }));
  await waitFor(() => expect(sent.at(-1)!.path).toMatch(/status=\w+&status=\w+/));
  expect(screen.getByRole('button', { name: '상태: 비공개 해제' })).toBeTruthy();
  fireEvent.click(status.getByRole('button', { name: '전체' }));
  await waitFor(() => expect(screen.queryByRole('button', { name: /^상태: / })).toBeNull());
});
