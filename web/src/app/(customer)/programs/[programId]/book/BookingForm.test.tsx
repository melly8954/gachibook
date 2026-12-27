import type { components } from '@gachibook/api-types';
import { act, cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog, stubServer } from '@/lib/testing';

import { BookingForm } from './BookingForm';

const replace = vi.fn();
vi.mock('next/navigation', () => ({
  usePathname: () => '/programs/12/book',
  useRouter: () => ({ replace, push: vi.fn(), back: vi.fn() }),
  useSearchParams: () => new URLSearchParams(window.location.search),
}));

type Schemas = components['schemas'];

const FORM: Schemas['BookingFormView'] = {
  programId: 12,
  programTitle: '주말 도자기 원데이 클래스',
  coverImageUrl: '/cover.jpg',
  hostActivityName: '흙과손',
  scheduleId: 5,
  sessionStartAts: ['2099-01-09T14:00:00+09:00'],
  roadAddress: '서울특별시 마포구 와우산로 94',
  detailAddress: '2층',
  unitPrice: 45000,
  remainingSeats: 3,
  maxPartySize: 4,
  selectableMaxPeople: 3,
  confirmMode: 'APPROVAL',
  guestCancelDueAt: '2099-01-08T14:00:00+09:00',
  cancellableAfterConfirm: true,
};
const BOOKED: Schemas['MyBookingDetail'] = {
  id: 77,
  bookingNumber: 'B-990105-0042',
  status: 'REQUESTED',
  people: 2,
  unitPrice: 45000,
  estimatedAmount: 90000,
  requestedAt: '2099-01-05T15:20:00+09:00',
  version: 0,
  reason: null,
  rejectDueAt: '2099-01-07T15:20:00+09:00',
  guestCancelDueAt: '2099-01-07T15:20:00+09:00',
  program: { id: 12, title: FORM.programTitle, coverImageUrl: '/cover.jpg', deleted: false, materials: null },
  sessionStartAts: FORM.sessionStartAts,
  roadAddress: FORM.roadAddress,
  detailAddress: '2층',
  host: null,
  announcements: [],
  availableActions: ['CANCEL', 'REDUCE_PEOPLE'],
};
const MEMBER = { id: 1, email: 'a@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 };

const rejected = (code: string, details: unknown = null, status = 422) => ({ status, error: { code, details } });

beforeEach(() => {
  stubDialog();
  window.scrollTo = vi.fn() as typeof window.scrollTo;
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  replace.mockClear();
});

function open(search: string, ...replies: Parameters<typeof stubServer>) {
  window.history.replaceState(null, '', `/programs/12/book${search}`);
  const sent = stubServer(...replies);
  renderInArea('customer', <BookingForm programId="12" member={MEMBER} />);
  return sent;
}
const button = (name: string | RegExp) => screen.getByRole<HTMLButtonElement>('button', { name });
const submit = (people: number) => screen.findByRole('button', { name: `${people}명 예약 신청` });
const askingToLeave = () => screen.queryByRole('dialog', { name: '이 화면에서 나갈까요?' });

it('인원을 바꾸면 예상 금액과 주소가 바뀌고, 고를 수 있는 범위를 넘지 못한다', async () => {
  open('?scheduleId=5&people=2', { data: FORM });
  await submit(2);
  expect(screen.getByText('90,000원')).toBeTruthy();
  for (const text of ['김가치', '010-1234-5678', /현장에서 호스트에게 직접 내요/, /1월 9일 \(금\) 오후 2:00/, /와우산로 94, 2층/]) {
    expect(screen.getByText(text)).toBeTruthy();
  }

  fireEvent.click(button('한 명 더하기'));
  expect(screen.getByText('135,000원')).toBeTruthy();
  expect(window.location.search).toBe('?scheduleId=5&people=3');
  expect(button('한 명 더하기').disabled).toBe(true);
  fireEvent.click(button('한 명 빼기'));
  fireEvent.click(button('한 명 빼기'));
  expect(button('한 명 빼기').disabled).toBe(true);
});

it.each([
  ['', 1],
  ['&people=abc', 1],
  ['&people=0', 1],
  ['&people=9', 3],
])('주소의 인원이 "%s"이면 %i명으로 시작한다', async (people, expected) => {
  open(`?scheduleId=5${people}`, { data: FORM });
  expect(await submit(expected)).toBeTruthy();
});

it('무료 프로그램은 가격과 예상 금액을 "무료"로 보인다', async () => {
  open('?scheduleId=5', { data: { ...FORM, unitPrice: 0 } });
  await submit(1);
  expect(screen.getAllByText(/무료/).length).toBeGreaterThan(0);
  expect(screen.queryByText(/0원/)).toBeNull();
});

it('확정되면 취소할 수 없는 일정이면 그렇게 알린다', async () => {
  open('?scheduleId=5', { data: { ...FORM, cancellableAfterConfirm: false } });
  expect(await screen.findByText(/확정되면 취소할 수 없어요/)).toBeTruthy();
});

it('신청하면 같은 자리에서 결과와 처리 기한을 보이고, 나갈 때 묻지 않는다', async () => {
  const sent = open('?scheduleId=5', { data: FORM }, { status: 201, data: BOOKED });
  await submit(1);
  fireEvent.click(button('한 명 더하기'));
  fireEvent.click(await submit(2));
  expect((await submit(2)).hasAttribute('disabled')).toBe(true);

  expect(await screen.findByRole('heading', { name: '예약을 신청했어요' })).toBeTruthy();
  expect(sent[1]).toEqual({
    method: 'POST',
    path: '/api/bookings',
    body: { scheduleId: 5, people: 2, unitPrice: 45000 },
  });
  expect(screen.getByText(/1월 7일 \(수\) 오후 3:20까지 확정되지 않으면/)).toBeTruthy();
  const link = screen.getByRole('link', { name: '예약 보기' });
  expect(link.getAttribute('href')).toBe('/bookings/77');
  link.addEventListener('click', (event) => event.preventDefault());
  // 양식이 사라진 것이 이탈 경고에 전해질 때까지 기다림
  await act(async () => {});
  fireEvent.click(link);
  expect(askingToLeave()).toBeNull();
});

it('바로 확정되는 프로그램은 확정됐다고 알린다', async () => {
  const confirmed = { ...BOOKED, status: 'CONFIRMED', rejectDueAt: null };
  open('?scheduleId=5', { data: { ...FORM, confirmMode: 'AUTO' } }, { status: 201, data: confirmed });
  fireEvent.click(await submit(1));
  expect(await screen.findByRole('heading', { name: '예약이 확정됐어요' })).toBeTruthy();
  expect(screen.queryByText(/자동으로 거절/)).toBeNull();
});

it('자리가 모자라면 남은 자리를 알리고 고를 수 있는 인원을 줄인다', async () => {
  open('?scheduleId=5&people=3', { data: FORM }, rejected('BOOKING_CAPACITY_EXCEEDED', { remainingSeats: 2 }));
  fireEvent.click(await submit(3));
  expect(await screen.findByText(/남은 자리가 2석이에요/)).toBeTruthy();
  expect(await submit(2)).toBeTruthy();
  expect(button('한 명 더하기').disabled).toBe(true);
});

it('가격이 바뀌면 새 가격과 예상 금액을 보이고 저절로 다시 신청하지 않는다', async () => {
  const sent = open(
    '?scheduleId=5&people=2',
    { data: FORM },
    rejected('BOOKING_PRICE_CHANGED', { unitPrice: 50000 }),
    { data: { ...FORM, unitPrice: 50000 } },
    { status: 201, data: BOOKED },
  );
  fireEvent.click(await submit(2));
  expect(await screen.findByText(/가격이 50,000원으로 바뀌었어요/)).toBeTruthy();
  expect(await screen.findByText('100,000원')).toBeTruthy();
  expect(sent).toHaveLength(3);

  fireEvent.click(await submit(2));
  await waitFor(() => expect(sent).toHaveLength(4));
  expect(sent[3].body).toEqual({ scheduleId: 5, people: 2, unitPrice: 50000 });
});

it.each([
  ['BOOKING_DUPLICATED', { bookingId: 77 }, '예약 보기', '/bookings/77'],
  ['BOOKING_UNAVAILABLE', { reason: 'DEADLINE_PASSED' }, '프로그램 보기', '/programs/12'],
  ['BOOKING_CAPACITY_EXCEEDED', { remainingSeats: 0 }, '프로그램 보기', '/programs/12'],
  ['BOOKING_OWN_PROGRAM', null, '프로그램 보기', '/programs/12'],
])('신청할 수 없으면(%s) 양식 대신 이유와 갈 곳을 보인다', async (code, details, name, href) => {
  open('?scheduleId=5', rejected(code, details));
  expect((await screen.findByRole('link', { name })).getAttribute('href')).toBe(href);
  expect(screen.queryByRole('button', { name: /예약 신청/ })).toBeNull();
});

it('응답을 받지 못하면 내 예약에서 확인하라고 안내한다', async () => {
  open('?scheduleId=5', { data: FORM });
  const button = await submit(1);
  vi.stubGlobal('fetch', async () => Promise.reject(new TypeError('Failed to fetch')));
  fireEvent.click(button);
  expect(await screen.findByText(/신청 결과를 받지 못했어요/)).toBeTruthy();
  expect(screen.getByRole('link', { name: '내 예약 보기' }).getAttribute('href')).toBe('/bookings');
});

it('로그인이 끝났으면 인원을 지닌 채 로그인 화면으로 보낸다', async () => {
  const loggedOut = rejected('UNAUTHENTICATED', null, 401);
  open('?scheduleId=5', { data: FORM }, loggedOut, loggedOut);
  await submit(1);
  fireEvent.click(button('한 명 더하기'));
  fireEvent.click(await submit(2));
  await waitFor(() =>
    expect(replace).toHaveBeenCalledWith(`/login?next=${encodeURIComponent('/programs/12/book?scheduleId=5&people=2')}`),
  );
});

it('인원을 바꾸고 나가려 하면 묻고, 머무르면 인원과 주소가 남는다', async () => {
  open('?scheduleId=5', { data: FORM });
  await submit(1);
  fireEvent.click(button('한 명 더하기'));
  fireEvent.click(button('한 명 더하기'));

  // 뒤로 가기로 옛 인원의 주소로 돌아온 상황
  act(() => {
    window.history.replaceState(null, '', '/programs/12/book?scheduleId=5');
    window.dispatchEvent(new PopStateEvent('popstate'));
  });
  fireEvent.click(within(askingToLeave()!).getByRole('button', { name: '머무르기' }));
  expect(askingToLeave()).toBeNull();
  expect(await submit(3)).toBeTruthy();
  expect(window.location.search).toBe('?scheduleId=5&people=3');
});
