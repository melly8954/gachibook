import type { components } from '@gachibook/api-types';
import { act, cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

import { HostBookingDetail } from './HostBookingDetail';

type Booking = components['schemas']['HostBookingDetail'];

vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/host/bookings/7',
}));

const BOOKING: Booking = {
  id: 7,
  bookingNumber: 'B-261227-0007',
  status: 'REQUESTED',
  people: 2,
  initialPeople: 2,
  unitPrice: 45000,
  estimatedAmount: 90000,
  requestedAt: '2026-12-27T06:20:00Z',
  lastChangedAt: '2026-12-27T06:20:00Z',
  version: 1,
  reason: null,
  rejectDueAt: '2026-12-29T06:20:00Z',
  hostCancelDueAt: '2027-01-09T05:00:00Z',
  noShowDueAt: null,
  noShowWithdrawDueAt: null,
  program: { id: 5, title: '주말 도자기 원데이 클래스', coverImageUrl: null, deleted: false },
  sessionStartAts: ['2027-01-09T05:00:00Z', '2027-01-16T05:00:00Z'],
  guestName: '김가치',
  guestPhone: '01012345678',
  availableActions: ['CONFIRM', 'REJECT', 'CANCEL'],
};
const PENDING = { count: 1 };

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

async function open(changes: Partial<Booking> = {}, ...replies: Parameters<typeof stubServer>) {
  const sent = stubServer({ data: { ...BOOKING, ...changes } }, ...replies);
  renderInHostCenter(<HostBookingDetail id="7" />);
  await screen.findByRole('heading', { name: '예약 B-261227-0007' });
  return sent;
}
const ACTIONS = ['확정', '거절', '호스트 취소', '노쇼로 표시', '노쇼 철회'];
const actions = () => ACTIONS.filter((name) => screen.queryByRole('button', { name }));
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const NO_DUE = { rejectDueAt: null, hostCancelDueAt: null };

it('신청됨은 자동 거절 기한과 함께 확정, 거절, 취소할 수 있다', async () => {
  await open();
  expect(actions()).toEqual(['확정', '거절', '호스트 취소']);
  expect(screen.getByText('2026-12-29 15:20까지 처리하지 않으면 자동으로 거절돼요.')).toBeTruthy();
  expect(screen.getByText('2027-01-09 14:00')).toBeTruthy();
  expect(screen.getByText('2027-01-16 14:00')).toBeTruthy();
  expect(screen.getByText('45,000원')).toBeTruthy();
  expect(screen.getByText(/^90,000원/)).toBeTruthy();
  expect(screen.getByText('010-1234-5678')).toBeTruthy();
});

it.each<[string, Partial<Booking>, string[], string | null]>([
  [
    '예약 확정',
    { status: 'CONFIRMED', rejectDueAt: null, availableActions: ['CANCEL'] },
    ['호스트 취소'],
    '2027-01-09 14:00까지 취소할 수 있어요.',
  ],
  [
    '참여 완료',
    { status: 'COMPLETED', ...NO_DUE, noShowDueAt: '2027-01-19T05:00:00Z', availableActions: ['MARK_NO_SHOW'] },
    ['노쇼로 표시'],
    '2027-01-19 14:00까지 노쇼로 표시할 수 있어요.',
  ],
  ['기한이 지난 완료', { status: 'COMPLETED', ...NO_DUE, noShowDueAt: '2027-01-19T05:00:00Z', availableActions: [] }, [], null],
  [
    '노쇼',
    { status: 'NO_SHOW', ...NO_DUE, noShowWithdrawDueAt: '2027-01-24T05:00:00Z', availableActions: ['WITHDRAW_NO_SHOW'] },
    ['노쇼 철회'],
    '2027-01-24 14:00까지 철회할 수 있어요.',
  ],
  ['손님 취소', { status: 'CANCELLED_BY_GUEST', ...NO_DUE, availableActions: [] }, [], null],
])('%s의 버튼과 기한', async (_, changes, buttons, due) => {
  await open(changes);
  expect(actions()).toEqual(buttons);
  if (due) {
    expect(screen.getByText(due)).toBeTruthy();
  } else {
    expect(screen.queryByText(/까지 .*(있어요|거절돼요)\.$/)).toBeNull();
  }
});

it('자동 거절 기한이 지난 신청됨은 버튼 대신 곧 거절로 바뀐다고 알린다', async () => {
  await open({ availableActions: [] });
  expect(actions()).toEqual([]);
  expect(screen.getByText('처리 기한이 지나 곧 거절로 바뀌어요.')).toBeTruthy();
  expect(screen.queryByText(/처리하지 않으면/)).toBeNull();
});

it('줄어든 인원은 처음 인원과 함께, 취소 사유는 이름으로 보인다', async () => {
  await open({
    status: 'CANCELLED_BY_GUEST',
    ...NO_DUE,
    initialPeople: 3,
    reason: { code: 'OTHER', text: '아이가 아파요' },
    availableActions: [],
  });
  expect(screen.getByText('2명 (처음 3명)')).toBeTruthy();
  expect(screen.getByText('기타')).toBeTruthy();
  expect(screen.getByText('아이가 아파요')).toBeTruthy();
});

it('탈퇴한 회원은 이름 대신 알리고 연락처를 비운다. 0원은 무료다', async () => {
  await open({ guestName: null, guestPhone: null, unitPrice: 0, estimatedAmount: 0 });
  expect(screen.getByText('탈퇴한 회원')).toBeTruthy();
  expect(screen.queryByText('연락처')).toBeNull();
  expect(screen.getAllByText('무료')).toHaveLength(2);
});

it('확정은 확인 창 없이 보내고 상세를 다시 읽는다', async () => {
  const confirmed = { ...BOOKING, status: 'CONFIRMED', rejectDueAt: null, availableActions: ['CANCEL'] };
  const sent = await open({}, { data: confirmed }, { data: confirmed }, { data: PENDING });
  click('확정');
  expect(await screen.findByText('예약을 확정했어요.')).toBeTruthy();
  await waitFor(() => expect(actions()).toEqual(['호스트 취소']));
  expect(sent[1]).toMatchObject({ method: 'POST', path: '/api/host/bookings/7/confirmation' });
});

it('거절은 사유를 적어야 보낸다', async () => {
  const rejected = { ...BOOKING, status: 'REJECTED', ...NO_DUE, availableActions: [], reason: { code: null, text: '단체 예약이에요.' } };
  const sent = await open({}, { data: rejected }, { data: rejected }, { data: PENDING });
  click('거절');
  click('예약 거절');
  await act(async () => undefined);
  expect(sent).toHaveLength(1);
  fireEvent.change(screen.getByLabelText(/거절 사유/), { target: { value: '단체 예약이에요.' } });
  click('예약 거절');
  expect(await screen.findByText('예약을 거절했어요.')).toBeTruthy();
  expect(sent[1]).toMatchObject({ path: '/api/host/bookings/7/rejection', body: { reason: '단체 예약이에요.' } });
});

it('사유를 적던 창을 닫으면 먼저 묻는다', async () => {
  await open();
  click('호스트 취소');
  const reason = screen.getByLabelText<HTMLTextAreaElement>(/취소 사유/);
  fireEvent.change(reason, { target: { value: '공방 사정이에요.' } });
  await act(async () => undefined);
  const dialog = () => screen.queryByRole('dialog', { name: '예약을 취소할까요?' });
  fireEvent.click(screen.getByRole('button', { name: '닫기' }));
  fireEvent.click(await screen.findByRole('button', { name: '머무르기' }));
  expect(dialog()).toBeTruthy();
  expect(reason.value).toBe('공방 사정이에요.');
  fireEvent.click(screen.getByRole('button', { name: '닫기' }));
  fireEvent.click(await screen.findByRole('button', { name: '나가기' }));
  await waitFor(() => expect(dialog()).toBeNull());
});

it('그사이 기한이 지났으면 이유를 알리고 다시 읽는다', async () => {
  const sent = await open(
    {},
    { status: 409, error: { code: 'BOOKING_DEADLINE_PASSED' } },
    { data: { ...BOOKING, availableActions: [] } },
    { data: PENDING },
  );
  click('확정');
  expect(await screen.findByText('서버가 준 안내예요.')).toBeTruthy();
  await waitFor(() => expect(actions()).toEqual([]));
  expect(sent[2]).toMatchObject({ method: 'GET', path: '/api/host/bookings/7' });
});
