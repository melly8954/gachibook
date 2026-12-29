import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

import { AreaProvider } from '@/lib/area/AreaProvider';

import { ScheduleList, type UpcomingSchedule } from './ScheduleList';

afterEach(cleanup);

const onSelect = vi.fn();
const schedule = (id: number, status: UpcomingSchedule['status'] = 'OPEN', remainingSeats = 3): UpcomingSchedule => ({
  id,
  status,
  remainingSeats,
  sessions: [`2099-01-${String(id).padStart(2, '0')}T14:00:00+09:00`],
});
const show = (schedules: UpcomingSchedule[], selectedId: number | null = null) =>
  render(
    <AreaProvider area="customer">
      <ScheduleList schedules={schedules} selectedId={selectedId} onSelect={onSelect} />
    </AreaProvider>,
  );
const rows = () => screen.getAllByRole<HTMLInputElement>('radio');

it('신청 가능한 일정만 고를 수 있고, 마감된 일정은 이유를 보인다', () => {
  show([schedule(1), schedule(2, 'SOLD_OUT', 0), schedule(3, 'CLOSED', 5)]);
  expect(rows().map((row) => row.disabled)).toEqual([false, true, true]);
  expect(screen.getByText('3자리 남음')).toBeTruthy();
  expect(screen.getByText('정원 마감')).toBeTruthy();
  expect(screen.getByText('예약 마감')).toBeTruthy();
  expect(screen.queryByText('5자리 남음')).toBeNull();

  fireEvent.click(rows()[0]);
  expect(onSelect).toHaveBeenCalledWith(1);
});

it('고른 일정을 부모가 정한다', () => {
  show([schedule(1), schedule(2)], 2);
  expect(rows().map((row) => row.checked)).toEqual([false, true]);
});

it('5개를 넘으면 "더 보기"로 펼친다', () => {
  show([1, 2, 3, 4, 5, 6, 7].map((id) => schedule(id)));
  // 넓은 화면은 칸 안에서 스크롤하므로 휴대폰 폭에서만 접음
  const folded = () => rows().filter((row) => row.closest('label')!.className.includes('max-md:hidden'));
  expect(folded()).toHaveLength(2);
  fireEvent.click(screen.getByRole('button', { name: '더 보기' }));
  expect(folded()).toHaveLength(0);
  expect(screen.queryByRole('button', { name: '더 보기' })).toBeNull();
});

it('5개까지는 "더 보기"가 없다', () => {
  show([1, 2, 3, 4, 5].map((id) => schedule(id)));
  expect(screen.queryByRole('button', { name: '더 보기' })).toBeNull();
});

it('두 달 이상이면 월 버튼으로 한 달씩 보이고, 고른 일정이 있는 달을 표시한다', () => {
  const inFebruary = { ...schedule(9), sessions: ['2099-02-03T14:00:00+09:00'] };
  show([schedule(1), schedule(2), inFebruary], 2);
  const months = () => within(screen.getByRole('group', { name: '달' })).getAllByRole('button');
  expect(months().map((month) => month.getAttribute('aria-pressed'))).toEqual(['true', 'false']);
  expect(rows()).toHaveLength(2);
  fireEvent.click(months()[1]);
  expect(rows().map((row) => row.value)).toEqual(['9']);
  expect(within(months()[0]).getByLabelText('고른 일정이 있는 달')).toBeTruthy();
});

it('한 달뿐이면 월 버튼을 두지 않는다', () => {
  show([schedule(1), schedule(2)]);
  expect(screen.queryByRole('group', { name: '달' })).toBeNull();
});

it('과정형은 첫 회차 아래에 회차 수와 끝나는 날을 보인다', () => {
  const sessions = ['2099-01-05T14:00:00+09:00', '2099-01-12T14:00:00+09:00'];
  show([{ ...schedule(1), sessions }]);
  expect(screen.getByText(/1월 5일 \(월\) 오후 2:00$/)).toBeTruthy();
  expect(screen.getByText(/^2회 · 매주 월요일 · .*1월 12일까지$/)).toBeTruthy();
});

it('일정이 없으면 안내한다', () => {
  show([]);
  expect(screen.getByText('지금 신청할 수 있는 일정이 없어요')).toBeTruthy();
  expect(screen.queryByRole('radio')).toBeNull();
});
