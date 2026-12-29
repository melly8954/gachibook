import { randomUUID } from 'node:crypto';

import { expect, test } from '@playwright/test';

import { openAdmin } from './hosts';
import { button, signUp } from './members';
import { dayAfter, openPrograms, publishProgram, row } from './programs';

const REASON = '사진에 다른 공방의 작품이 들어 있음';

test('프로그램을 비공개하면 손님에게 안 보이고 받은 신청은 처리되며, 해제 뒤 호스트가 다시 공개한다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const title = `도자기${randomUUID().slice(0, 8)}`;
  await openPrograms(page, browser);
  const programId = await publishProgram(page, { title, level: '입문', price: 45_000, startDate: dayAfter(5) });

  const guest = await (await browser.newContext()).newPage();
  const email = await signUp(guest);
  await guest.goto(`/programs/${programId}`);
  await guest.getByText('10자리 남음').click();
  await guest.getByRole('link', { name: '예약하기' }).click();
  await button(guest, '1명 예약 신청').click();
  await expect(guest.getByText('확정을 기다려요')).toBeVisible();

  const admin = await openAdmin(browser);
  await admin.goto('/admin/programs');
  await admin.getByRole('textbox', { name: '제목' }).fill(title);
  await button(admin, '검색').click();
  await expect(row(admin, title)).toContainText('손님에게 보임');
  await admin.getByRole('link', { name: title }).click();
  await expect(row(admin, `${dayAfter(5)} 14:00`)).toContainText('예정');
  await button(admin, '운영자 비공개').click();
  const dialog = admin.getByRole('dialog', { name: '운영자 비공개' });
  await dialog.getByLabel('비공개 사유').fill(REASON);
  await dialog.getByRole('button', { name: '운영자 비공개' }).click();
  await expect(admin.getByText('프로그램을 비공개했습니다.')).toBeVisible();
  await expect(admin.getByText(`사유: ${REASON}`)).toBeVisible();

  const list = `/programs?keyword=${encodeURIComponent(title)}`;
  await guest.goto(list);
  await expect(guest.getByText('조건에 맞는 프로그램이 없어요.', { exact: false })).toBeVisible();

  await page.goto(`/host/programs/${programId}`);
  await expect(page.getByText(`사유: ${REASON}`)).toBeVisible();
  await page.getByRole('link', { name: /^예약/ }).click();
  await row(page, title).getByRole('link').first().click();
  await button(page, '확정').click();
  await expect(page.getByText('예약을 확정했어요.')).toBeVisible();

  // 예약 상세의 이력과 회원 상세의 예약 이력에서 같은 예약을 찾는다
  await admin.goto(`/admin/bookings?programTitle=${encodeURIComponent(title)}`);
  await row(admin, title).getByRole('link').click();
  await expect(admin.getByRole('row').filter({ hasText: '호스트' }).filter({ hasText: '예약 확정' })).toBeVisible();
  await admin.getByRole('link', { name: '김가치' }).click();
  await expect(admin.getByText(email)).toBeVisible();
  await expect(row(admin, title)).toContainText('예약 확정');

  await admin.goto(`/admin/programs/${programId}`);
  await button(admin, '비공개 해제').click();
  await expect(admin.getByText('호스트가 다시 공개해야 손님에게 보입니다.')).toBeVisible();
  await expect(button(admin, '비공개 해제')).toHaveCount(0);

  await page.goto(`/host/programs/${programId}`);
  await button(page, '공개하기').click();
  await expect(page.getByText('프로그램을 공개했어요.')).toBeVisible();
  await guest.goto(list);
  await expect(guest.getByText(title).first()).toBeVisible();
  await admin.context().close();
  await guest.context().close();
});
