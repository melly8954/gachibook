import type { components } from '@gachibook/api-types';
import { router, Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';

import BookScreen from '@/app/programs/[programId]/book';
import { ToastProvider } from '@/components/feedback/Toast';
import { AppText } from '@/components/ui/AppText';
import { ApiProvider } from '@/lib/api/ApiProvider';
import { clearTokens, saveTokens } from '@/lib/member/tokenStore';

type Schemas = components['schemas'];

const FORM: Schemas['BookingFormView'] = {
  programId: 12,
  programTitle: '주말 도자기 원데이 클래스',
  coverImageUrl: 'http://files.example/a.jpg',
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
  program: { id: 12, title: FORM.programTitle, coverImageUrl: FORM.coverImageUrl, deleted: false, materials: null },
  sessionStartAts: FORM.sessionStartAts,
  roadAddress: FORM.roadAddress,
  detailAddress: '2층',
  host: null,
  announcements: [],
  availableActions: ['CANCEL', 'REDUCE_PEOPLE'],
};
const MEMBER = { id: 1, email: 'a@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 };

const ok = (data: unknown) => ({ status: 200, json: async () => ({ success: true, data, error: null }) });
const refuse = (code: string, details: unknown = null, status = 422) => ({
  status,
  json: async () => ({
    success: false,
    data: null,
    error: { code, message: '신청할 수 없어요.', fieldErrors: null, details, traceId: '' },
  }),
});

let form: () => unknown;
let book: () => unknown;
let sent: unknown[];

beforeEach(async () => {
  form = () => ok(FORM);
  book = () => ok(BOOKED);
  sent = [];
  globalThis.fetch = jest.fn(async (url: string, init: { method: string; body?: string }) => {
    switch (`${init.method} ${new URL(url).pathname}`) {
      case 'GET /api/me':
        return ok(MEMBER);
      case 'GET /api/booking-form':
        return form();
      case 'POST /api/bookings':
        sent.push(JSON.parse(init.body ?? ''));
        return book();
      default:
        return refuse('UNAUTHENTICATED', null, 401);
    }
  }) as unknown as typeof fetch;
  await saveTokens({ accessToken: 'access', refreshToken: 'refresh' });
});

/** 프로그램 상세 위에 신청 화면을 연다 */
async function open(search = '?scheduleId=5') {
  const app = await renderRouter(
    {
      _layout: () => (
        <ToastProvider>
          <ApiProvider>
            <Stack screenOptions={{ headerShown: false }} />
          </ApiProvider>
        </ToastProvider>
      ),
      index: () => null,
      bookings: () => <AppText>내 예약 목록</AppText>,
      'bookings/[id]': () => <AppText>예약 상세 내용</AppText>,
      'programs/[programId]': () => <AppText>프로그램 내용</AppText>,
      'programs/[programId]/book': BookScreen,
      login: () => <AppText>로그인 내용</AppText>,
    },
    { initialUrl: '/programs/12' },
  );
  await act(() => router.push(`/programs/12/book${search}` as '/'));
  return app;
}
const button = (name: string) => screen.getByRole('button', { name });
const press = (name: string) => fireEvent.press(button(name));
const submit = (people: number) => screen.findByRole('button', { name: `${people}명 예약 신청` });

it('인원을 바꾸면 예상 금액이 바뀌고, 고를 수 있는 범위를 넘지 못한다', async () => {
  await open('?scheduleId=5&people=2');
  await submit(2);
  for (const text of ['90,000원', '김가치', '010-1234-5678', /현장에서 호스트에게 직접 내요/, /와우산로 94, 2층/]) {
    expect(screen.getByText(text)).toBeTruthy();
  }
  await press('한 명 더하기');
  expect(screen.getByText('135,000원')).toBeTruthy();
  expect(button('한 명 더하기')).toBeDisabled();
  await press('한 명 빼기');
  await press('한 명 빼기');
  expect(button('한 명 빼기')).toBeDisabled();
});

it.each([
  ['', 1],
  ['&people=abc', 1],
  ['&people=9', 3],
])('경로의 인원이 "%s"이면 %i명으로 시작한다', async (people, expected) => {
  await open(`?scheduleId=5${people}`);
  expect(await submit(expected)).toBeTruthy();
});

it('처리 중에는 다시 누를 수 없고, 끝나면 같은 자리에서 결과를 보인다', async () => {
  let answer: (value: unknown) => void = () => undefined;
  book = () => new Promise((resolve) => (answer = resolve));
  await open();
  await submit(1);
  await press('한 명 더하기');
  await fireEvent.press(await submit(2));
  await waitFor(() => expect(button('2명 예약 신청')).toBeDisabled());
  await fireEvent.press(await submit(2));
  await act(async () => answer(ok(BOOKED)));

  expect(await screen.findByText('예약을 신청했어요')).toBeTruthy();
  expect(sent).toEqual([{ scheduleId: 5, people: 2, unitPrice: 45000 }]);
  expect(screen.getByText(/1월 7일 \(수\) 오후 3:20까지 확정되지 않으면/)).toBeTruthy();
  await press('예약 보기');
  expect(await screen.findByText('예약 상세 내용')).toBeTruthy();
});

it('자리가 모자라면 남은 자리를 알리고 고를 수 있는 인원을 줄인다', async () => {
  book = () => refuse('BOOKING_CAPACITY_EXCEEDED', { remainingSeats: 2 });
  await open('?scheduleId=5&people=3');
  await fireEvent.press(await submit(3));
  expect(await screen.findByText(/남은 자리가 2석이에요/)).toBeTruthy();
  expect(await submit(2)).toBeTruthy();
  expect(button('한 명 더하기')).toBeDisabled();
});

it('가격이 바뀌면 새 가격과 예상 금액을 보이고 저절로 다시 신청하지 않는다', async () => {
  book = () => {
    form = () => ok({ ...FORM, unitPrice: 50000 });
    return refuse('BOOKING_PRICE_CHANGED', { unitPrice: 50000 });
  };
  await open('?scheduleId=5&people=2');
  await fireEvent.press(await submit(2));
  expect(await screen.findByText(/가격이 50,000원으로 바뀌었어요/)).toBeTruthy();
  expect(await screen.findByText('100,000원')).toBeTruthy();
  expect(sent).toHaveLength(1);

  book = () => ok(BOOKED);
  await fireEvent.press(await submit(2));
  await waitFor(() => expect(sent[1]).toEqual({ scheduleId: 5, people: 2, unitPrice: 50000 }));
});

it.each([
  ['BOOKING_DUPLICATED', { bookingId: 77 }, '예약 보기', '예약 상세 내용'],
  ['BOOKING_CAPACITY_EXCEEDED', { remainingSeats: 0 }, '프로그램 보기', '프로그램 내용'],
])('신청할 수 없으면(%s) 양식 대신 이유와 갈 곳을 보인다', async (code, details, name, destination) => {
  form = () => refuse(code, details);
  await open();
  await fireEvent.press(await screen.findByRole('button', { name }));
  expect(await screen.findByText(destination)).toBeTruthy();
});

it('응답을 받지 못하면 내 예약에서 확인하라고 안내한다', async () => {
  book = () => Promise.reject(new TypeError('Network request failed'));
  await open();
  await submit(1);
  await press('한 명 더하기');
  await fireEvent.press(await submit(2));
  expect(await screen.findByText(/신청 결과를 받지 못했어요/)).toBeTruthy();
  await press('내 예약 보기');
  expect(await screen.findByText('내 예약 목록')).toBeTruthy();
});

it('인원을 바꾸고 나가려 하면 묻고, 머무르면 고른 인원이 남는다', async () => {
  const app = await open();
  await submit(1);
  await press('한 명 더하기');
  await press('뒤로 가기');
  expect(await screen.findByText('이 화면에서 나갈까요?')).toBeTruthy();
  await press('머무르기');
  expect(await submit(2)).toBeTruthy();

  await press('뒤로 가기');
  await press('나가기');
  await waitFor(() => expect(app.getPathname()).toBe('/programs/12'));
});

it('로그인하지 않았으면 일정과 인원을 지닌 채 로그인 화면으로 보낸다', async () => {
  await clearTokens();
  const app = await open('?scheduleId=5&people=2');
  await waitFor(() => expect(app.getPathname()).toBe('/login'));
  expect(app.getSearchParams()).toEqual({ next: '/programs/12/book?scheduleId=5&people=2' });
});

it('신청하다 로그인이 만료되면 묻지 않고 고른 인원을 지닌 채 보내고, 돌아오면 인원이 남아 있다', async () => {
  book = () => refuse('UNAUTHENTICATED', null, 401);
  const app = await open();
  await submit(1);
  await press('한 명 더하기');
  await fireEvent.press(await submit(2));
  await waitFor(() => expect(app.getPathname()).toBe('/login'));
  const { next } = app.getSearchParams();
  expect(next).toBe('/programs/12/book?scheduleId=5&people=2');
  expect(screen.queryByText('이 화면에서 나갈까요?')).toBeNull();

  await saveTokens({ accessToken: 'access', refreshToken: 'refresh' });
  await act(() => router.dismissTo(next as '/'));
  expect(await submit(2)).toBeTruthy();
});
