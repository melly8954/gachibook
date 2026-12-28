import type { components } from '@gachibook/api-types';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { ProgramCard } from './ProgramCard';

type Program = components['schemas']['ProgramCard'];

const PROGRAM: Program = {
  id: 12,
  title: '주말 도자기 원데이 클래스',
  hostActivityName: '흙과손',
  coverImageUrl: '/cover.jpg',
  category: { id: 1, name: '공예', icon: 'AMPHORA' },
  regionName: '마포구',
  level: 'INTRO',
  durationMinutes: 150,
  price: 45000,
  schedule: { firstStartAt: '2027-01-09T14:00:00+09:00', status: 'OPEN', remainingSeats: 3 },
  otherScheduleCount: 2,
  badges: ['SEATS_LOW', 'DEADLINE_SOON'],
};

const show = (changes: Partial<Program> = {}) =>
  render(<ProgramCard program={{ ...PROGRAM, ...changes }} categoryOrder={0} />);

beforeEach(() => {
  vi.useFakeTimers({ now: new Date('2027-01-02T00:00:00+09:00') });
});

afterEach(() => {
  vi.useRealTimers();
  cleanup();
});

it('카드의 표시 항목을 보이고 상세로 연결한다', () => {
  show();
  expect(screen.getByRole('link').getAttribute('href')).toBe('/programs/12');
  expect(screen.getByRole('heading').textContent).toBe('주말 도자기 원데이 클래스');
  for (const text of ['공예 · 마포구', '입문 · 2시간 30분', '1월 9일 (토) 오후 2:00 외 2개', '45,000원', '정원 마감 임박', '일정 마감 임박']) {
    expect(screen.getByText(text)).toBeTruthy();
  }
});

it('0원은 무료이고, 일정이 하나뿐이면 "외 N개"가 없다', () => {
  show({ price: 0, otherScheduleCount: 0, badges: ['SOLD_OUT'] });
  expect(screen.getByText('무료')).toBeTruthy();
  expect(screen.getByText('1월 9일 (토) 오후 2:00')).toBeTruthy();
  expect(screen.getByText('정원 마감')).toBeTruthy();
});
