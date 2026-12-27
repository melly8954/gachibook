import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

import { ScheduleForm, toCopiedValues, toScheduleValues } from './ScheduleForm';
import { renderInHostCenter } from '@/lib/testing';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }) }));

type ScheduleDetail = components['schemas']['ScheduleDetail'];
type Props = React.ComponentProps<typeof ScheduleForm>;

const SCHEDULE: ScheduleDetail = {
  id: 41,
  status: 'UPCOMING',
  started: false,
  bookingClosed: false,
  sessions: [
    { startAt: '2027-01-13T10:00:00Z', endAt: '2027-01-13T12:30:00Z' },
    { startAt: '2027-01-20T10:30:00Z', endAt: '2027-01-20T13:00:00Z' },
  ],
  capacity: 10,
  hasActiveBooking: false,
  deletable: true,
  takenSeats: 0,
  remainingSeats: 10,
  pendingBookingCount: 0,
  announcementCount: 0,
  announceable: false,
  cancelReason: null,
  cancelledAt: null,
  version: 2,
};

afterEach(cleanup);

const open = (props: Partial<Props>) => {
  const onSave = vi.fn(async () => undefined);
  renderInHostCenter(<ScheduleForm type="COURSE" durationMinutes={150} bookingCloseHours={3} submitLabel="등록" onSave={onSave} {...props} />);
  return onSave;
};
const values = (label: RegExp) => screen.queryAllByLabelText<HTMLInputElement>(label).map(({ value }) => value);
const fill = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } });

it('단회형은 회차 칸이 하나이고 더할 수 없다', () => {
  open({ type: 'SINGLE' });
  expect(values(/날짜$/)).toHaveLength(1);
  expect(screen.queryByRole('button', { name: '회차 추가' })).toBeNull();
  expect(screen.queryByRole('button', { name: /지우기$/ })).toBeNull();
});

it('과정형은 회차 2개부터 시작해 더하고 뺀다', () => {
  open({});
  expect(values(/날짜$/)).toHaveLength(2);
  const remove = () => screen.getByRole<HTMLButtonElement>('button', { name: '1회차 지우기' });
  expect(remove().disabled).toBe(true);
  fill('2회차 날짜', '2027-01-20');
  fireEvent.click(screen.getByRole('button', { name: '회차 추가' }));
  expect(values(/날짜$/)).toHaveLength(3);
  fireEvent.click(remove());
  expect(values(/날짜$/)).toEqual(['2027-01-20', '']);
});

it('회차를 더해도 빈 칸으로 옮겨 가지 않아 이어서 더할 수 있다', () => {
  open({});
  const add = screen.getByRole('button', { name: '회차 추가' });
  add.focus();
  fireEvent.click(add);
  expect(document.activeElement).toBe(add);
  fireEvent.click(add);
  expect(values(/날짜$/)).toHaveLength(4);
  expect(screen.queryByText('시작 일시를 입력해 주세요.')).toBeNull();
});

it('소요 시간으로 계산한 끝 시각을 회차마다 보인다', () => {
  open({});
  fill('1회차 날짜', '2027-01-13');
  fill('1회차 시작 시각', '19:00');
  expect(screen.getByText('21:30에 끝나요')).toBeTruthy();
  // 자정을 넘기면 날짜도 보인다
  fill('2회차 날짜', '2027-01-20');
  fill('2회차 시작 시각', '22:00');
  expect(screen.getByText('2027-01-21 00:30에 끝나요')).toBeTruthy();
});

it('복사하면 정원과 시각만 채우고 날짜는 비운다', () => {
  open({ defaultValues: toCopiedValues(SCHEDULE) });
  expect(values(/날짜$/)).toEqual(['', '']);
  expect(values(/시작 시각$/)).toEqual(['19:00', '19:30']);
  expect(values(/^정원/)).toEqual(['10']);
});

it('한국 시각으로 보내고, 서버가 준 회차 오류를 그 회차에 보인다', async () => {
  const { ApiClientError } = await import('@gachibook/shared');
  const onSave = vi.fn().mockRejectedValue(
    new ApiClientError(400, {
      code: 'VALIDATION_FAILED',
      message: '',
      details: null,
      traceId: '',
      fieldErrors: [{ field: 'sessions[1].startAt', message: '앞 회차보다 뒤의 일시를 입력해 주세요.' }],
    }),
  );
  open({ defaultValues: toScheduleValues(SCHEDULE), onSave });
  fireEvent.click(screen.getByRole('button', { name: '등록' }));
  expect(await screen.findByText('앞 회차보다 뒤의 일시를 입력해 주세요.')).toBeTruthy();
  await waitFor(() => expect(document.activeElement).toBe(screen.getByLabelText('2회차 날짜')));
  expect(onSave).toHaveBeenCalledWith({
    sessions: [{ startAt: '2027-01-13T19:00:00+09:00' }, { startAt: '2027-01-20T19:30:00+09:00' }],
    capacity: 10,
    version: 2,
  });
});

it('활성 예약이 있으면 회차를 잠그고 정원만 바꿔 저장한다', async () => {
  const onSave = open({ defaultValues: toScheduleValues(SCHEDULE), sessionsLocked: true });
  expect(screen.getByLabelText<HTMLInputElement>('1회차 날짜').disabled).toBe(true);
  expect(screen.getByLabelText<HTMLInputElement>('2회차 시작 시각').disabled).toBe(true);
  expect(screen.queryByRole('button', { name: '회차 추가' })).toBeNull();
  expect(screen.queryByRole('button', { name: /지우기$/ })).toBeNull();
  fireEvent.change(screen.getByLabelText(/^정원/), { target: { value: '12' } });
  fireEvent.click(screen.getByRole('button', { name: '등록' }));
  await waitFor(() =>
    expect(onSave).toHaveBeenCalledWith({
      sessions: [{ startAt: '2027-01-13T19:00:00+09:00' }, { startAt: '2027-01-20T19:30:00+09:00' }],
      capacity: 12,
      version: 2,
    }),
  );
});

it.each([
  [3, true],
  [0, false],
  [null, false],
])('예약 마감이 %s시간 전이면 그 안에 시작하는 일정은 안 된다고 미리 알리는지: %s', (bookingCloseHours, shown) => {
  open({ bookingCloseHours });
  expect(screen.queryByText(/예약을 시작 3시간 전에 마감하므로/) !== null).toBe(shown);
});
