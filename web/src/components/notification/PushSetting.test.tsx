import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

import { renderInArea, stubServer } from '@/lib/testing';

import { PushSetting } from './PushSetting';

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const open = async () => {
  renderInArea('customer', <PushSetting api="/api/me/notification-settings" name="sessionReminderPush" label="전날 안내 푸시" />);
  return screen.findByRole('switch', { name: '전날 안내 푸시' });
};

it('누르면 바로 저장하고 서버가 준 값을 보인다', async () => {
  const sent = stubServer({ data: { sessionReminderPush: true } }, { data: { sessionReminderPush: false } });
  const toggle = await open();
  expect(toggle.getAttribute('aria-checked')).toBe('true');
  fireEvent.click(toggle);
  await waitFor(() => expect(toggle.getAttribute('aria-checked')).toBe('false'));
  expect(screen.getByText('전날 안내 푸시를 껐어요.')).toBeTruthy();
  expect(sent[1]).toEqual({
    method: 'PUT',
    path: '/api/me/notification-settings',
    body: { sessionReminderPush: false },
  });
});

it('저장하지 못하면 켜진 채로 두고 알린다', async () => {
  stubServer({ data: { sessionReminderPush: true } }, { status: 500, error: { code: 'INTERNAL_ERROR' } });
  const toggle = await open();
  fireEvent.click(toggle);
  await screen.findByRole('alert');
  expect(toggle.getAttribute('aria-checked')).toBe('true');
});
