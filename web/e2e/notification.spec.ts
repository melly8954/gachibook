import { randomUUID } from 'node:crypto';

import { expect, test } from '@playwright/test';

import { button, signUp } from './members';
import { dayAfter, openPrograms, publishProgram } from './programs';

test('신청과 확정이 상대의 화면에 바로 안내되고, 눌러서 열면 읽음이 된다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const title = `도자기${randomUUID().slice(0, 8)}`;
  await openPrograms(page, browser);
  const programId = await publishProgram(page, { title, level: '입문', price: 45_000, startDate: dayAfter(5) });
  const hostBell = page.getByRole('navigation', { name: /메뉴/ }).getByRole('link', { name: /^알림함/ });
  await expect(hostBell).toHaveAccessibleName('알림함');

  const guest = await (await browser.newContext()).newPage();
  await signUp(guest);
  await guest.goto(`/programs/${programId}`);
  await guest.getByText('10자리 남음').click();
  await guest.getByRole('link', { name: '예약하기' }).click();
  await button(guest, '1명 예약 신청').click();
  // 호스트 센터를 새로 열지 않아도 안내와 숫자가 보인다 (009 FR-006)
  const arrived = page.getByRole('status').getByRole('link', { name: new RegExp(`${title} .*1명이 신청했어요`) });
  await arrived.click();
  await expect(page).toHaveURL(/\/host\/bookings\/\d+$/);
  await expect(hostBell).toHaveAccessibleName('알림함');
  await expect(guest.getByRole('heading', { name: '예약을 신청했어요' })).toBeVisible();

  await button(page, '확정').click();
  const guestBell = guest.getByRole('link', { name: '알림함, 안 읽은 알림 1개' });
  await expect(guest.getByRole('status').getByText(new RegExp(`${title} .*예약이 확정됐어요`))).toBeVisible();
  await guestBell.click();
  await expect(guest).toHaveURL('/notifications');
  await expect(guest.getByText('1건 · 최신순')).toBeVisible();
  await guest.getByRole('main').getByRole('button', { name: new RegExp(title) }).click();
  await guest.getByRole('dialog', { name: new RegExp(title) }).getByRole('link', { name: '자세히 보기' }).click();
  await expect(guest).toHaveURL(/\/bookings\/\d+$/);
  await expect(guest.getByText('예약됐어요')).toBeVisible();
  await expect(guest.getByRole('link', { name: '알림함', exact: true })).toBeVisible();
  await guest.context().close();

  // 호스트의 알림함에도 읽은 채로 남아 있다
  await hostBell.click();
  await expect(page).toHaveURL('/host/notifications');
  await expect(page.getByRole('main').getByRole('button', { name: new RegExp(title) })).toBeVisible();
  await expect(button(page, '모두 읽음')).toBeDisabled();
});
