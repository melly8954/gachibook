import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog } from '@/lib/testing';

import { AdminProgramDetail } from './AdminProgramDetail';

type Program = components['schemas']['AdminProgramDetail'];

vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/admin/programs/7',
  useSearchParams: () => new URLSearchParams(),
}));

const API = '/api/admin/programs/7';
const PROGRAM: Program = {
  id: 7,
  title: '도자기 클래스',
  status: 'PUBLIC',
  type: null,
  category: null,
  intro: null,
  images: [],
  zipCode: null,
  roadAddress: null,
  detailAddress: null,
  sido: null,
  sigungu: null,
  price: null,
  maxPartySize: null,
  bookingCloseHours: null,
  confirmMode: null,
  level: null,
  durationMinutes: null,
  inclusions: null,
  materials: null,
  guestVisibility: 'VISIBLE',
  operatorHiddenReason: null,
  hasSchedule: false,
  hasActiveBooking: false,
  hostMemberId: 3,
  hostActivityName: '흙과손',
  createdAt: '2026-12-17T01:00:00Z',
  deletedAt: null,
  availableActions: ['HIDE'],
};

let program: Program;
let process: () => { status?: number; error?: object };
let sent: { path: string; body: unknown }[];

beforeEach(() => {
  program = PROGRAM;
  sent = [];
  stubDialog();
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    let status = 200;
    let data: unknown = program;
    let error: object | undefined;
    if (init.method === 'POST') {
      sent.push({ path, body: init.body ? JSON.parse(String(init.body)) : undefined });
      ({ status = 200, error } = process());
    } else if (path.startsWith(`${API}/schedules`)) {
      data = { items: [], page: 1, size: 10, totalElements: 0, totalPages: 0 };
    }
    const failure = error && { message: '', fieldErrors: null, details: null, traceId: '', ...error };
    return new Response(JSON.stringify({ success: !error, data: error ? null : data, error: failure ?? null }), { status });
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const open = () => renderInArea('admin', <AdminProgramDetail id="7" />);
const actions = () =>
  screen.queryAllByRole('button').map(({ textContent }) => textContent).filter((name) => name?.includes('비공개'));

it('사유를 받아 비공개하고 다시 읽는다. 창은 신청과 예약이 어떻게 되는지 알린다', async () => {
  process = () => {
    program = { ...PROGRAM, status: 'OPERATOR_HIDDEN', guestVisibility: null, operatorHiddenReason: '사진 도용', availableActions: ['RELEASE'] };
    return {};
  };
  open();
  fireEvent.click(await screen.findByRole('button', { name: '운영자 비공개' }));
  const dialog = within(screen.getByRole('dialog', { name: '운영자 비공개' }));
  for (const text of ['새 신청을 받지 않습니다', '이미 들어온 예약은 호스트가 계속 처리합니다', '호스트에게 보입니다']) {
    expect(dialog.getByText(text, { exact: false })).toBeTruthy();
  }
  fireEvent.change(dialog.getByRole('textbox', { name: /비공개 사유/ }), { target: { value: '사진 도용' } });
  fireEvent.click(dialog.getByRole('button', { name: '운영자 비공개' }));
  expect(await screen.findByText('사유: 사진 도용')).toBeTruthy();
  expect(sent).toEqual([{ path: `${API}/hiding`, body: { reason: '사진 도용' } }]);
  expect(actions()).toEqual(['비공개 해제']);
});

it('해제는 바로 처리하고, 호스트가 다시 공개해야 보인다고 알린다', async () => {
  program = { ...PROGRAM, status: 'OPERATOR_HIDDEN', operatorHiddenReason: '사진 도용', availableActions: ['RELEASE'] };
  process = () => {
    program = { ...PROGRAM, status: 'PRIVATE', guestVisibility: null, availableActions: ['HIDE'] };
    return {};
  };
  open();
  fireEvent.click(await screen.findByRole('button', { name: '비공개 해제' }));
  expect(await screen.findByText(/호스트가 다시 공개해야 손님에게 보입니다/)).toBeTruthy();
  await waitFor(() => expect(actions()).toEqual(['운영자 비공개']));
  expect(sent[0].path).toBe(`${API}/hiding-release`);
});

it('그사이 삭제됐으면 지금 상태를 알리고 다시 읽어 처리 버튼을 없앤다', async () => {
  process = () => {
    program = { ...PROGRAM, guestVisibility: null, deletedAt: '2026-12-26T01:00:00Z', availableActions: [] };
    return { status: 409, error: { code: 'ALREADY_PROCESSED', details: { currentStatus: 'DELETED' } } };
  };
  open();
  fireEvent.click(await screen.findByRole('button', { name: '운영자 비공개' }));
  const dialog = within(screen.getByRole('dialog', { name: '운영자 비공개' }));
  fireEvent.change(dialog.getByRole('textbox', { name: /비공개 사유/ }), { target: { value: '사진 도용' } });
  fireEvent.click(dialog.getByRole('button', { name: '운영자 비공개' }));
  expect((await screen.findByRole('alert')).textContent).toContain('현재 상태: 삭제됨');
  await waitFor(() => expect(actions()).toEqual([]));
});
