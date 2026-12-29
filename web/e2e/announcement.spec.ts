import { randomUUID } from 'node:crypto';

import { expect, test } from '@playwright/test';

import { button, signUp } from './members';
import { dayAfter, openPrograms, publishProgram, row } from './programs';

test('일정의 손님에게 보낸 안내가 예약 상세에 보이고, 하루에 세 번까지만 보낸다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const title = `도자기${randomUUID().slice(0, 8)}`;
  const startDate = dayAfter(5);
  await openPrograms(page, browser);
  const programId = await publishProgram(page, { title, level: '입문', price: 45_000, startDate });
  const schedule = row(page, `${startDate} 14:00`);
  await page.goto(`/host/programs/${programId}/schedules`);
  // 받을 손님이 없으면 버튼이 없다
  await expect(schedule).toBeVisible();
  await expect(schedule.getByRole('button', { name: '손님 안내' })).toHaveCount(0);

  const guest = await (await browser.newContext()).newPage();
  await signUp(guest);
  await guest.goto(`/programs/${programId}`);
  await guest.getByText('10자리 남음').click();
  await guest.getByRole('link', { name: '예약하기' }).click();
  await button(guest, '1명 예약 신청').click();
  await expect(guest.getByRole('heading', { name: '예약을 신청했어요' })).toBeVisible();

  await page.reload();
  const dialog = page.getByRole('dialog', { name: '손님에게 안내 보내기' });
  const contents = ['주차가 어려워요.\n걸어서 와 주세요.', '앞치마를 가져와 주세요.', '10분 일찍 와 주세요.'];
  for (const [index, content] of contents.entries()) {
    await schedule.getByRole('button', { name: '손님 안내' }).click();
    await expect(dialog.getByText(`오늘 ${3 - index}번 더 보낼 수 있어요.`)).toBeVisible();
    await dialog.getByLabel('안내 글').fill(content);
    await dialog.getByRole('button', { name: '안내 보내기' }).click();
    await expect(dialog).toBeHidden();
    await expect(schedule.getByRole('button', { name: `${index + 1}건` })).toBeVisible();
  }

  // 네 번째는 보낼 수 없고, 지난 안내는 볼 수 있다
  await schedule.getByRole('button', { name: '3건' }).click();
  await expect(dialog.getByText(/내일 다시 보낼 수 있어요/)).toBeVisible();
  await expect(dialog.getByLabel('안내 글')).toBeDisabled();
  await expect(dialog.getByRole('button', { name: '안내 보내기' })).toBeDisabled();
  await expect(dialog.getByRole('listitem')).toHaveCount(3);

  await guest.goto('/notifications');
  await guest
    .getByRole('main')
    .getByRole('button', { name: new RegExp(`${title}의 호스트가 안내를 보냈어요`) })
    .first()
    .click();
  await guest.getByRole('dialog').getByRole('link', { name: '자세히 보기' }).click();
  await expect(guest).toHaveURL(/\/bookings\/\d+$/);
  const heading = guest.getByRole('heading', { name: '호스트 안내' });
  await expect(heading).toBeVisible();
  // 진행 단계도 목록이라 안내 구역 안에서만 셈
  const shown = guest.locator('section').filter({ has: heading }).getByRole('listitem');
  for (const [index, content] of [...contents].reverse().entries()) {
    await expect(shown.nth(index)).toContainText(content);
  }
  await guest.context().close();
});
