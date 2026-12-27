import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { LeaveScope } from '@/components/form/LeaveScope';
import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

import { AnnouncementDialog } from './AnnouncementDialog';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }) }));

type Announcements = components['schemas']['ScheduleAnnouncements'];

const API = '/api/host/programs/12/schedules/41/announcements';
const NONE: Announcements = { items: [], recipientCount: 3, remainingToday: 3, sendable: true };
const SENT = { id: 5, content: '주차가 어려워요.', recipientCount: 2, sentAt: '2099-01-08T10:20:00+09:00' };

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

async function open(first: Announcements, announceable = true, ...replies: Parameters<typeof stubServer>) {
  const onClose = vi.fn();
  const sent = stubServer({ data: first }, ...replies);
  renderInHostCenter(
    <LeaveScope>
      <AnnouncementDialog
        open
        api="/api/host/programs/12/schedules"
        scheduleId={41}
        scheduleName="2099-01-09 14:00"
        announceable={announceable}
        onClose={onClose}
      />
    </LeaveScope>,
  );
  await waitFor(() => expect(screen.queryByText('보낸 안내')).toBeTruthy());
  return { onClose, sent };
}
const content = () => screen.queryByLabelText<HTMLTextAreaElement>(/^안내 글/);
const write = (value: string) => fireEvent.change(content()!, { target: { value } });
const press = (name: string) => fireEvent.click(screen.getByRole('button', { name }));

it('받을 손님 수, 남은 횟수, 글자 수를 보이고 보낸다', async () => {
  const after = { ...NONE, items: [SENT], remainingToday: 2 };
  const { onClose, sent } = await open(NONE, true, { status: 201, data: after }, { data: after });
  expect(screen.getByText(/예약한 손님 3명/)).toBeTruthy();
  expect(screen.getByText(/오늘 3번 더/)).toBeTruthy();
  expect(screen.getByText(/앞으로 예약하는 손님에게도 보여요/)).toBeTruthy();
  expect(screen.getByText('아직 보낸 안내가 없어요.')).toBeTruthy();
  // 서버와 같이 앞뒤 공백을 빼고 글자 단위로 셈
  write(' 주차가 어려워요😀 ');
  expect(await screen.findByText('9 / 500자')).toBeTruthy();
  press('안내 보내기');
  await waitFor(() => expect(onClose).toHaveBeenCalled());
  expect(sent[1]).toEqual({ method: 'POST', path: API, body: { content: '주차가 어려워요😀' } });
  expect(screen.getByText('손님에게 안내를 보냈어요.')).toBeTruthy();
});

it('비었거나 500자를 넘으면 보내지 않는다', async () => {
  const { sent } = await open(NONE);
  for (const value of ['  ', '가'.repeat(501)]) {
    write(value);
    press('안내 보내기');
    expect(await screen.findByText('안내 글은 1~500자로 입력해 주세요.')).toBeTruthy();
  }
  expect(sent).toHaveLength(1);
});

it('오늘 3번 보냈으면 입력을 막고 내일 보낼 수 있다고 알린다', async () => {
  await open({ items: [SENT], recipientCount: 3, remainingToday: 0, sendable: false });
  expect(screen.getByText(/내일 다시 보낼 수 있어요/)).toBeTruthy();
  expect(content()?.disabled).toBe(true);
  expect(screen.getByRole<HTMLButtonElement>('button', { name: '안내 보내기' }).disabled).toBe(true);
});

it('보낼 수 없는 일정은 지난 안내만 보인다', async () => {
  const erased = { ...SENT, id: 4, content: null };
  await open({ items: [SENT, erased], recipientCount: 0, remainingToday: 3, sendable: false }, false);
  expect(screen.getByText('주차가 어려워요.')).toBeTruthy();
  expect(screen.getAllByText('2099-01-08 10:20 · 2명')).toHaveLength(2);
  expect(screen.getByText('탈퇴한 손님이 있어 내용을 지웠어요')).toBeTruthy();
  expect(content()).toBeNull();
  expect(screen.queryByRole('button', { name: '안내 보내기' })).toBeNull();
});

it('적던 글이 있으면 닫기 전에 묻는다', async () => {
  const { onClose } = await open(NONE);
  write('주차');
  await screen.findByText('2 / 500자');
  press('닫기');
  expect(onClose).not.toHaveBeenCalled();
  press('나가기');
  expect(onClose).toHaveBeenCalled();
});

it('거절되면 이유를 알리고 쓰던 글을 남긴다', async () => {
  const error = { code: 'ANNOUNCEMENT_NO_RECIPIENT', message: '안내를 받을 손님이 없어요.' };
  const { onClose } = await open(NONE, true, { status: 422, error }, { data: NONE });
  write('주차');
  press('안내 보내기');
  expect(await screen.findByText('안내를 받을 손님이 없어요.')).toBeTruthy();
  await waitFor(() => expect(onClose).toHaveBeenCalled());
  expect(content()?.value).toBe('주차');
});
