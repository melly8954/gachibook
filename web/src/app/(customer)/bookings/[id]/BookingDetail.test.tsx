import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog, stubServer } from '@/lib/testing';

import { BookingDetail } from './BookingDetail';

vi.mock('next/navigation', () => ({
  usePathname: () => '/bookings/77',
  useRouter: () => ({ replace: vi.fn(), push: vi.fn(), back: vi.fn() }),
}));

type Booking = components['schemas']['MyBookingDetail'];

const HOST = {
  id: 7,
  activityName: '흙과손',
  intro: '흙을 만지는 공방이에요.',
  profileImageUrl: null,
  activeSince: '2098-12',
  spaceImageUrls: [],
  phone: null,
};
const BOOKING: Booking = {
  id: 77,
  bookingNumber: 'B-990105-0042',
  status: 'REQUESTED',
  people: 3,
  unitPrice: 45000,
  estimatedAmount: 135000,
  requestedAt: '2099-01-05T15:20:00+09:00',
  version: 4,
  reason: null,
  rejectDueAt: '2099-01-07T15:20:00+09:00',
  guestCancelDueAt: '2099-01-07T15:20:00+09:00',
  program: { id: 12, title: '주말 도자기 원데이 클래스', coverImageUrl: '/cover.jpg', deleted: false, materials: '앞치마' },
  sessionStartAts: ['2099-01-09T14:00:00+09:00'],
  roadAddress: '서울특별시 마포구 와우산로 94',
  detailAddress: '2층',
  host: HOST,
  announcements: [],
  availableActions: ['CANCEL', 'REDUCE_PEOPLE'],
};
const CONFIRMED: Partial<Booking> = {
  status: 'CONFIRMED',
  rejectDueAt: null,
  guestCancelDueAt: '2099-01-08T14:00:00+09:00',
  host: { ...HOST, phone: '01098765432' },
};
const CLOSED: Partial<Booking> = { rejectDueAt: null, guestCancelDueAt: null, availableActions: [] };

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

async function open(changes: Partial<Booking> = {}, ...replies: Parameters<typeof stubServer>) {
  const sent = stubServer({ data: { ...BOOKING, ...changes } }, ...replies);
  const reply = fetch;
  // 호스트 구역이 따로 부르는 목록은 예약 요청의 차례에 넣지 않음
  vi.stubGlobal('fetch', async (path: string, init?: RequestInit) =>
    /^\/api\/(programs|categories)/.test(path)
      ? new Response(JSON.stringify({ success: true, data: { items: [], nextCursor: null, totalElements: 2 }, error: null }))
      : reply(path, init),
  );
  renderInArea('customer', <BookingDetail id="77" />);
  await screen.findByText(/B-990105-0042/);
  return sent;
}
const actions = () =>
  ['인원 줄이기', '예약 취소'].filter((name) => screen.queryByRole('button', { name, hidden: false }) !== null);
const press = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const inDialog = (dialog: string | RegExp) => within(screen.getByRole('dialog', { name: dialog }));

it('신청됨은 자동 거절 기한과 할 수 있는 동작을 보인다', async () => {
  await open();
  expect(screen.getByText('확정을 기다려요')).toBeTruthy();
  expect(screen.getByText(/1월 7일 \(수\) 오후 3:20까지 확정되지 않으면 자동으로 거절돼요/)).toBeTruthy();
  expect(actions()).toEqual(['인원 줄이기', '예약 취소']);
  expect(screen.queryByText('연락처')).toBeNull();
  expect(screen.getByRole('listitem', { current: 'step' }).textContent).toBe('2확정');
  expect(screen.getByRole('button', { name: /^흙과손/ })).toBeTruthy();
  expect(screen.getByText('예약이 확정되면 연락처가 보여요')).toBeTruthy();
  expect(screen.queryByRole('button', { name: '연락처 복사' })).toBeNull();
  for (const text of ['3명', '45,000원', '135,000원', '앞치마', /와우산로 94, 2층/]) {
    expect(screen.getAllByText(text).length).toBeGreaterThan(0);
  }
  expect(screen.getByRole('link', { name: BOOKING.program.title }).getAttribute('href')).toBe('/programs/12');
});

it('호스트가 보낸 안내를 보낸 시각과 함께 보인다', async () => {
  await open({
    announcements: [
      { id: 6, content: '10분 일찍 와 주세요.', sentAt: '2099-01-08T18:00:00+09:00' },
      { id: 5, content: '주차가 어려워요.', sentAt: '2099-01-06T10:20:00+09:00' },
    ],
  });
  const section = screen.getByRole('heading', { name: '호스트 안내' }).closest('section')!;
  expect(within(section).getAllByRole('listitem').map(({ textContent }) => textContent)).toEqual([
    expect.stringMatching(/1월 8일 .*오후 6:0010분 일찍 와 주세요\.$/),
    expect.stringMatching(/1월 6일 .*오전 10:20주차가 어려워요\.$/),
  ]);
});

it('보낸 안내가 없으면 안내 자리를 두지 않는다', async () => {
  await open();
  expect(screen.queryByRole('heading', { name: '호스트 안내' })).toBeNull();
});

it('자동 거절 기한이 지난 신청됨은 버튼 대신 곧 거절된다고 알린다', async () => {
  await open({ availableActions: [] });
  expect(screen.getByText(/처리 기한이 지나 곧 거절로 바뀌어요/)).toBeTruthy();
  expect(actions()).toEqual([]);
});

it('확정됨은 취소 기한과 호스트 연락처를 보인다', async () => {
  await open(CONFIRMED);
  expect(screen.getByText(/1월 8일 \(목\) 오후 2:00까지 취소/)).toBeTruthy();
  expect(screen.getByRole('link', { name: '010-9876-5432' }).getAttribute('href')).toBe('tel:01098765432');
  expect(actions()).toEqual(['인원 줄이기', '예약 취소']);
});

it('호스트를 누르면 소개가 있는 아래의 호스트 구역으로 내려간다', async () => {
  vi.stubGlobal('matchMedia', () => ({ matches: false }));
  const scroll = (HTMLElement.prototype.scrollIntoView = vi.fn());
  await open(CONFIRMED);
  press('흙과손');
  expect(scroll).toHaveBeenCalled();
  const section = screen.getByRole('heading', { name: '호스트' }).closest('section')!;
  expect(section.contains(document.activeElement)).toBe(true);
  expect(section.textContent).toContain('흙을 만지는 공방이에요.');
  expect((await within(section).findByRole('link', { name: '프로그램 모두 보기' })).getAttribute('href')).toBe(
    '/programs?hostId=7',
  );
});

it('확정됨은 연락처를 복사할 수 있다', async () => {
  await open(CONFIRMED);
  const writeText = vi.fn(async () => undefined);
  vi.stubGlobal('navigator', { clipboard: { writeText } });
  press('연락처 복사');
  expect(await screen.findByText('연락처를 복사했어요.')).toBeTruthy();
  expect(writeText).toHaveBeenCalledWith('010-9876-5432');
});

it('취소 기한이 지난 확정됨은 버튼 대신 호스트에게 연락하라고 안내한다', async () => {
  await open({ ...CONFIRMED, availableActions: [] });
  expect(screen.getByText(/호스트에게 연락해 주세요/)).toBeTruthy();
  expect(screen.queryByText(/인원을 늘리려면/)).toBeNull();
  expect(screen.getByRole('link', { name: '010-9876-5432' })).toBeTruthy();
  expect(actions()).toEqual([]);
});

it.each<[Booking['status'], string, Booking['reason'], string[]]>([
  ['REJECTED', '거절됐어요', { code: 'EXPIRED', text: null }, ['기한 안에 확정되지 않음']],
  ['REJECTED', '거절됐어요', { code: null, text: '재료가 떨어졌어요.' }, ['재료가 떨어졌어요.']],
  ['CANCELLED_BY_GUEST', '내가 취소했어요', { code: 'OTHER', text: '이사해요.' }, ['기타', '이사해요.']],
  ['CANCELLED_BY_GUEST', '내가 취소했어요', null, []],
  ['CANCELLED_BY_HOST', '호스트가 취소했어요', { code: null, text: '강사 사정' }, ['강사 사정']],
  ['COMPLETED', '다녀왔어요', null, []],
  ['NO_SHOW', '참여하지 않았어요', null, []],
])('%s는 "%s"와 사유를 보이고 할 수 있는 동작이 없다', async (status, label, reason, texts) => {
  await open({ ...CLOSED, status, reason });
  expect(screen.getByText(label)).toBeTruthy();
  for (const text of texts) {
    expect(screen.getByText(text)).toBeTruthy();
  }
  expect(screen.queryAllByText('사유')).toHaveLength(reason ? 1 : 0);
  expect(actions()).toEqual([]);
  expect(screen.queryByRole('list', { name: '진행 단계' }) !== null).toBe(status === 'COMPLETED');
});

it('과정형은 지난 회차와 다음 회차를 구분한다', async () => {
  const sessionStartAts = ['2020-01-06T14:00:00+09:00', '2099-01-05T14:00:00+09:00', '2099-01-12T14:00:00+09:00'];
  await open({ ...CONFIRMED, sessionStartAts });
  expect(screen.getByText('다음은 2회차예요')).toBeTruthy();
  expect(screen.getByText('지난 회차').parentElement?.textContent).toBe('지난 회차 6일 (월)');
  expect(screen.getByText('다음 회차', { selector: 'li *' }).parentElement?.textContent).toBe('다음 회차 5일 (월)');
});

it('인원이 1명이면 취소만 할 수 있다', async () => {
  await open({ people: 1, availableActions: ['CANCEL'] });
  expect(actions()).toEqual(['예약 취소']);
  expect(screen.getByText(/인원을 늘리려면 취소한 뒤 다시 신청/)).toBeTruthy();
});

it('삭제된 프로그램은 링크가 없고, 비워진 주소와 준비물은 두지 않는다', async () => {
  await open({
    ...CLOSED,
    status: 'COMPLETED',
    program: { ...BOOKING.program, deleted: true, coverImageUrl: null, materials: null },
    roadAddress: null,
    detailAddress: null,
  });
  expect(screen.getByText('삭제됨')).toBeTruthy();
  expect(screen.queryByRole('link', { name: BOOKING.program.title })).toBeNull();
  expect(screen.queryByRole('heading', { name: '장소' })).toBeNull();
  expect(screen.queryByRole('heading', { name: '준비물' })).toBeNull();
});

it('사유를 고르지 않아도 취소된다', async () => {
  const cancelled = { ...BOOKING, ...CLOSED, status: 'CANCELLED_BY_GUEST' };
  const sent = await open({}, { data: cancelled }, { data: cancelled });
  press('예약 취소');
  fireEvent.click(inDialog('예약을 취소할까요?').getByRole('button', { name: '예약 취소' }));
  expect(await screen.findByText('내가 취소했어요')).toBeTruthy();
  expect(sent[1]).toEqual({
    method: 'POST',
    path: '/api/bookings/77/cancellation',
    body: { reasonCode: null, reasonText: null },
  });
});

it('기타 사유의 글을 함께 보내고, 적던 창을 닫을 때는 묻는다', async () => {
  const sent = await open({}, { data: BOOKING }, { data: BOOKING });
  press('예약 취소');
  const dialog = inDialog('예약을 취소할까요?');
  expect(dialog.queryByRole('textbox')).toBeNull();
  fireEvent.change(dialog.getByRole('combobox'), { target: { value: 'OTHER' } });
  fireEvent.change(dialog.getByRole('textbox'), { target: { value: ' 이사해요. ' } });

  fireEvent.click(dialog.getByRole('button', { name: '닫기' }));
  fireEvent.click(inDialog('이 화면에서 나갈까요?').getByRole('button', { name: '머무르기' }));
  expect(dialog.getByRole<HTMLInputElement>('textbox').value).toBe(' 이사해요. ');

  fireEvent.click(dialog.getByRole('button', { name: '예약 취소' }));
  await waitFor(() => expect(sent[1]?.body).toEqual({ reasonCode: 'OTHER', reasonText: '이사해요.' }));
});

it('인원을 줄일 때 바뀔 금액과 다시 늘릴 수 없음을 알린다', async () => {
  const reduced = { ...BOOKING, people: 1, estimatedAmount: 45000, version: 5 };
  const sent = await open({}, { data: reduced }, { data: reduced });
  press('인원 줄이기');
  const dialog = inDialog('인원 줄이기');
  expect(dialog.getByText('90,000원')).toBeTruthy();
  expect(dialog.getByText(/다시 늘릴 수 없어요/)).toBeTruthy();
  expect(dialog.getByRole<HTMLButtonElement>('button', { name: '한 명 더하기' }).disabled).toBe(true);
  fireEvent.click(dialog.getByRole('button', { name: '한 명 빼기' }));
  fireEvent.click(dialog.getByRole('button', { name: '인원 줄이기' }));
  await waitFor(() => expect(sent).toHaveLength(3));
  expect(sent[1]).toEqual({ method: 'PUT', path: '/api/bookings/77/people', body: { people: 1, version: 4 } });
});

it.each([
  ['CONFLICT_MODIFIED', 409, null],
  ['BOOKING_DEADLINE_PASSED', 422, { dueAt: '2099-01-07T15:20:00+09:00' }],
  ['ALREADY_PROCESSED', 409, { currentStatus: 'REJECTED' }],
])('처리가 %s로 거절되면 알리고 다시 읽는다', async (code, status, details) => {
  const latest = { ...BOOKING, ...CLOSED, status: 'REJECTED' };
  const sent = await open({}, { status, error: { code, details } }, { data: latest });
  press('인원 줄이기');
  fireEvent.click(inDialog('인원 줄이기').getByRole('button', { name: '인원 줄이기' }));
  expect(await screen.findByRole('alert')).toBeTruthy();
  expect(await screen.findByText('거절됐어요')).toBeTruthy();
  expect(sent).toHaveLength(3);
});
