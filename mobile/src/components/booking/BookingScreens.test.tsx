import type { components } from '@gachibook/api-types';
import { Stack } from 'expo-router';
import { fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';

import BookingsScreen from '@/app/(tabs)/bookings';
import BookingScreen from '@/app/bookings/[id]';
import { ToastProvider } from '@/components/feedback/Toast';
import { ApiProvider } from '@/lib/api/ApiProvider';
import { saveTokens } from '@/lib/member/tokenStore';

jest.mock('react-native-webview', () => ({ WebView: () => null }));

type Schemas = components['schemas'];

const ITEM: Schemas['MyBookingItem'] = {
  id: 77,
  bookingNumber: 'B-990105-0042',
  status: 'CONFIRMED',
  people: 3,
  firstSessionStartAt: '2099-01-09T14:00:00+09:00',
  sessionCount: 4,
  programTitle: '도자기 정규반',
  programDeleted: true,
  coverImageUrl: null,
};
const BOOKING: Schemas['MyBookingDetail'] = {
  id: 77,
  bookingNumber: 'B-990105-0042',
  status: 'CONFIRMED',
  people: 3,
  unitPrice: 45000,
  estimatedAmount: 135000,
  requestedAt: '2099-01-05T15:20:00+09:00',
  version: 2,
  reason: null,
  rejectDueAt: null,
  guestCancelDueAt: '2099-01-08T14:00:00+09:00',
  program: { id: 12, title: '도자기 정규반', coverImageUrl: null, deleted: false, materials: '앞치마' },
  sessionStartAts: ['2099-01-09T14:00:00+09:00'],
  roadAddress: '서울특별시 마포구 와우산로 94',
  detailAddress: '2층',
  host: {
    id: 7,
    activityName: '흙과손',
    intro: '흙을 만지는 공방이에요.',
    profileImageUrl: null,
    activeSince: '2098-12',
    spaceImageUrls: [],
    phone: '01098765432',
  },
  announcements: [],
  availableActions: ['CANCEL', 'REDUCE_PEOPLE'],
};
const CANCELLED: Partial<Schemas['MyBookingDetail']> = {
  status: 'CANCELLED_BY_GUEST',
  reason: { code: 'OTHER', text: '비가 와서요' },
  host: null,
  availableActions: [],
};

const ok = (data: unknown) => ({ status: 200, json: async () => ({ success: true, data, error: null }) });
const refuse = (status: number, code: string, message = '', details: unknown = null) => ({
  status,
  json: async () => ({ success: false, data: null, error: { code, message, fieldErrors: null, details, traceId: '' } }),
});

let booking: Schemas['MyBookingDetail'];
let process: () => unknown;
let sent: { api: string; json: unknown }[];
let tabs: (string | null)[];

beforeEach(async () => {
  booking = BOOKING;
  process = () => ok(null);
  sent = [];
  tabs = [];
  globalThis.fetch = jest.fn(async (input: string, { method, body }: { method: string; body?: string }) => {
    const { pathname, searchParams } = new URL(input);
    if (method !== 'GET') {
      sent.push({ api: `${method} ${pathname}`, json: JSON.parse(body ?? 'null') });
      return process();
    }
    switch (pathname) {
      case '/api/me':
        return ok({ id: 1, email: 'a@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 });
      case '/api/bookings': {
        const tab = searchParams.get('tab');
        tabs.push(tab);
        return ok({ items: tab === 'UPCOMING' ? [ITEM] : [], nextCursor: null, totalElements: 1 });
      }
      // 호스트 구역이 따로 부르는 목록
      case '/api/programs':
      case '/api/categories':
        return ok({ items: [], nextCursor: null, totalElements: 2 });
      default:
        return ok(booking);
    }
  }) as unknown as typeof fetch;
  await saveTokens({ accessToken: 'access', refreshToken: 'refresh' });
});

const open = (initialUrl: string) =>
  renderRouter(
    {
      _layout: () => (
        <ToastProvider>
          <ApiProvider>
            <Stack screenOptions={{ headerShown: false }} />
          </ApiProvider>
        </ToastProvider>
      ),
      index: () => null,
      programs: () => null,
      bookings: BookingsScreen,
      'bookings/[id]': BookingScreen,
    },
    { initialUrl },
  );
const press = (name: string) => fireEvent.press(screen.getByRole('button', { name }));
/** 창을 연 버튼과 창 안의 버튼이 같은 이름이면 창 안의 것을 누른다 */
const pressLast = (name: string) => fireEvent.press(screen.getAllByRole('button', { name }).at(-1)!);

describe('C-05 내 예약 목록', () => {
  it('탭마다 나누어 보이고, 카드를 누르면 상세로 간다', async () => {
    const app = await open('/bookings');
    expect(await screen.findByText('도자기 정규반')).toBeTruthy();
    expect(screen.getByText(/외 3회 · 3명/)).toBeTruthy();
    expect(screen.getByText('삭제됨')).toBeTruthy();

    await fireEvent.press(screen.getByRole('tab', { name: '취소·거절' }));
    expect(await screen.findByText('취소되거나 거절된 예약이 없어요')).toBeTruthy();
    expect(tabs).toEqual(['UPCOMING', 'CLOSED']);

    await fireEvent.press(screen.getByRole('tab', { name: '예정' }));
    await fireEvent.press(await screen.findByRole('link', { name: /도자기 정규반/ }));
    await waitFor(() => expect(app.getPathname()).toBe('/bookings/77'));
  });
});

describe('C-06 내 예약 상세', () => {
  it('호스트가 보낸 안내를 보낸 시각과 함께 보인다', async () => {
    booking = {
      ...BOOKING,
      announcements: [{ id: 3, content: '주차가 어려워요.\n걸어서 와 주세요.', sentAt: '2099-01-08T18:30:00+09:00' }],
    };
    await open('/bookings/77');
    expect(await screen.findByText('호스트 안내')).toBeTruthy();
    expect(screen.getByText('주차가 어려워요.\n걸어서 와 주세요.')).toBeTruthy();
    expect(screen.getByText(/1월 8일 \(목\) 오후 6:30/)).toBeTruthy();
  });

  it('확정 전에도 호스트를 보이고, 자동 거절 기한을 상태 상자에서 알린다', async () => {
    booking = {
      ...BOOKING,
      status: 'REQUESTED',
      rejectDueAt: '2099-01-07T15:20:00+09:00',
      host: { ...BOOKING.host!, phone: null },
    };
    await open('/bookings/77');
    expect(await screen.findByText('호스트의 확정을 기다리고 있어요')).toBeTruthy();
    expect(screen.getByText(/1월 7일 \(수\) 오후 3:20까지 확정되지 않으면 자동으로 거절돼요/)).toBeTruthy();
    expect(screen.getByLabelText('확정, 지금 단계')).toBeTruthy();
    expect(screen.getByRole('button', { name: '호스트 흙과손' })).toBeTruthy();
    expect(screen.getByText('예약이 확정되면 연락처가 보여요')).toBeTruthy();
  });

  it('과정형은 지난 회차와 다음 회차를 구분한다', async () => {
    const sessionStartAts = ['2020-01-06', '2099-01-05', '2099-01-12'].map((date) => `${date}T14:00:00+09:00`);
    booking = { ...BOOKING, sessionStartAts };
    await open('/bookings/77');
    expect(await screen.findByText('다음은 2회차예요')).toBeTruthy();
    expect(screen.getByLabelText('지난 회차 6일 (월)')).toBeTruthy();
    expect(screen.getByLabelText('다음 회차 5일 (월)')).toBeTruthy();
  });

  it('확정 예약의 기한과 호스트 연락처를 보이고, 사유를 골라 취소한다', async () => {
    await open('/bookings/77');
    expect(await screen.findByText(/1월 8일 \(목\) 오후 2:00까지 취소할 수 있어요/)).toBeTruthy();
    expect(screen.getByText('010-9876-5432')).toBeTruthy();
    expect(screen.getByText('앞치마')).toBeTruthy();

    await press('예약 취소');
    await fireEvent.press(screen.getByRole('radio', { name: '기타' }));
    await fireEvent.changeText(screen.getByLabelText('기타 사유 (선택)'), ' 비가 와서요 ');
    process = () => {
      booking = { ...BOOKING, ...CANCELLED };
      return ok(null);
    };
    await pressLast('예약 취소');
    expect(await screen.findByText('내가 취소했어요')).toBeTruthy();
    expect(sent).toEqual([
      { api: 'POST /api/bookings/77/cancellation', json: { reasonCode: 'OTHER', reasonText: '비가 와서요' } },
    ]);
    expect(screen.getByText('기타\n비가 와서요')).toBeTruthy();
    expect(screen.queryByRole('button', { name: '예약 취소' })).toBeNull();
  });

  it('001 FR-012: 사유를 적던 취소 창을 닫으면 묻고, 머무르면 적은 글이 남는다', async () => {
    await open('/bookings/77');
    await screen.findByText('010-9876-5432');
    await press('예약 취소');
    await fireEvent.press(screen.getByRole('radio', { name: '기타' }));
    await fireEvent.changeText(screen.getByLabelText('기타 사유 (선택)'), '비가 와서요');
    await press('닫기');
    expect(await screen.findByText('이 화면에서 나갈까요?')).toBeTruthy();
    await press('머무르기');
    expect(screen.getByDisplayValue('비가 와서요')).toBeTruthy();

    await press('닫기');
    await press('나가기');
    expect(screen.queryByText('예약을 취소할까요?')).toBeNull();
    await press('예약 취소');
    expect(screen.queryByDisplayValue('비가 와서요')).toBeNull();
  });

  it('바뀔 금액을 보이고 지금 버전으로 인원을 줄인다', async () => {
    await open('/bookings/77');
    await screen.findByText('010-9876-5432');
    await press('인원 줄이기');
    expect(screen.getByText('90,000원')).toBeTruthy();
    await press('한 명 빼기');
    expect(screen.getAllByText('45,000원')).toHaveLength(2);
    await pressLast('인원 줄이기');
    await waitFor(() => expect(sent).toEqual([{ api: 'PUT /api/bookings/77/people', json: { people: 1, version: 2 } }]));
  });

  it('호스트 구역에서 소개를 보고 그 호스트의 프로그램으로 간다', async () => {
    const app = await open('/bookings/77');
    expect(await screen.findByRole('button', { name: '호스트 흙과손' })).toBeTruthy();
    expect(screen.getByText('흙을 만지는 공방이에요.')).toBeTruthy();
    await fireEvent.press(await screen.findByRole('button', { name: '프로그램 모두 보기' }));
    await waitFor(() => expect(app.getPathname()).toBe('/programs'));
    expect(app.getSearchParams()).toEqual({ hostId: '7' });
  });

  it('인원이 1명이면 취소만 할 수 있고, 인원을 늘리는 방법을 안내한다', async () => {
    booking = { ...BOOKING, people: 1, availableActions: ['CANCEL'] };
    await open('/bookings/77');
    expect(await screen.findByText(/인원을 늘리려면 취소한 뒤 다시 신청/)).toBeTruthy();
    expect(screen.getByRole('button', { name: '예약 취소' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: '인원 줄이기' })).toBeNull();
  });

  it('그사이 이미 처리됐으면 현재 상태를 알리고 다시 읽는다', async () => {
    await open('/bookings/77');
    await screen.findByText('010-9876-5432');
    process = () => {
      booking = { ...BOOKING, status: 'CANCELLED_BY_HOST', reason: null, host: null, availableActions: [] };
      return refuse(409, 'ALREADY_PROCESSED', '', { currentStatus: 'CANCELLED_BY_HOST' });
    };
    await press('예약 취소');
    await pressLast('예약 취소');
    expect(await screen.findByText('이미 처리됐어요. 현재 상태: 호스트가 취소했어요')).toBeTruthy();
    expect(await screen.findByText('호스트가 취소했어요')).toBeTruthy();
  });

  it.each<[string, Partial<Schemas['MyBookingDetail']>, RegExp]>([
    ['확정 예약의 취소 기한이 지났으면', {}, /호스트에게 연락해 주세요/],
    ['신청의 처리 기한이 지났으면', { status: 'REQUESTED', host: null }, /곧 거절로 바뀌어요/],
  ])('%s 버튼 대신 이유를 보인다', async (_, changes, reason) => {
    booking = { ...BOOKING, ...changes, availableActions: [] };
    await open('/bookings/77');
    expect(await screen.findByText(reason)).toBeTruthy();
    expect(screen.queryByRole('button', { name: '예약 취소' })).toBeNull();
  });
});
