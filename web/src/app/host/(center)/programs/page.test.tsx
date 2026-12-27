import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

import Page from './page';

const host = vi.hoisted(() => ({ suspension: null as object | null }));
vi.mock('@/components/host/HostCenter', () => ({ useMyHost: () => host }));
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/host/programs',
  useSearchParams: () => new URLSearchParams(),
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
const PRIVATE = { ...PROGRAM, status: 'PRIVATE' };

beforeEach(() => {
  host.suspension = null;
  stubDialog();
  vi.stubGlobal('ResizeObserver', class { observe() {} disconnect() {} });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const findSwitch = () => screen.findByRole<HTMLButtonElement>('switch', { name: '도자기 클래스 공개' });

it('공개 스위치를 끄면 확인한 뒤에만 비공개로 바꾸고 목록을 다시 읽는다', async () => {
  const sent = stubServer(page(PROGRAM), {}, page(PRIVATE));
  renderInHostCenter(<Page />);
  fireEvent.click(await findSwitch());
  const dialog = screen.getByRole('dialog', { name: '프로그램을 비공개로 바꿀까요?' });
  expect(sent).toHaveLength(1);
  fireEvent.click(within(dialog).getByRole('button', { name: '비공개로 바꾸기' }));
  await waitFor(async () => expect((await findSwitch()).getAttribute('aria-checked')).toBe('false'));
  expect(sent[1]).toMatchObject({ method: 'POST', path: '/api/host/programs/1/unpublication' });
});

it('비공개 프로그램은 확인 창에서 결과를 알리고, 읽은 버전으로 공개한다', async () => {
  const program = { ...PRIVATE, upcomingScheduleCount: 0 };
  const sent = stubServer(page(program), {}, page({ ...program, status: 'PUBLIC' }));
  renderInHostCenter(<Page />);
  fireEvent.click(await findSwitch());
  const dialog = screen.getByRole('dialog', { name: '프로그램을 공개할까요?' });
  expect(dialog.textContent).toContain('예약 가능한 일정이 없어요.');
  fireEvent.click(within(dialog).getByRole('button', { name: '공개하기' }));
  await waitFor(() => expect(sent).toHaveLength(3));
  expect(sent[1]).toMatchObject({ method: 'POST', path: '/api/host/programs/1/publication', body: { version: 5 } });
});

it.each([
  ['DRAFT', '작성 중'],
  ['OPERATOR_HIDDEN', '운영자 비공개'],
])('%s 상태에는 스위치 없이 상태만 보인다', async (status, label) => {
  stubServer(page({ ...PROGRAM, status }));
  renderInHostCenter(<Page />);
  const row = (await screen.findByRole('link', { name: '도자기 클래스' })).closest('tr')!;
  expect(within(row).getByText(label)).toBeTruthy();
  expect(within(row).queryByRole('switch')).toBeNull();
});

it.each([
  ['PUBLIC', false],
  ['PRIVATE', true],
])('정지 중에 %s 프로그램의 스위치를 막는지: %s', async (status, disabled) => {
  host.suspension = {};
  stubServer(page({ ...PROGRAM, status }));
  renderInHostCenter(<Page />);
  expect((await findSwitch()).disabled).toBe(disabled);
});

// 006 FR-011
it.each([
  ['PRIVATE', ['복제', '삭제']],
  ['OPERATOR_HIDDEN', ['삭제']],
])('%s 상태의 더 보기에는 %s만 있다', async (status, items) => {
  stubServer(page({ ...PROGRAM, status }));
  renderInHostCenter(<Page />);
  const row = (await screen.findByRole('link', { name: '도자기 클래스' })).closest('tr')!;
  const names = within(row).getAllByRole('button', { hidden: true }).map(({ textContent }) => textContent);
  expect(names.filter((name) => name === '복제' || name === '삭제')).toEqual(items);
});
