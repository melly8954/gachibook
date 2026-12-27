import { readFile } from 'node:fs/promises';

import { expect, test } from '@playwright/test';

import { openAdmin } from './hosts';
import { button, signUp } from './members';
import { mockApi, mockOperatorLogin, ok } from './mockApi';

test('최고 관리자는 사유를 적어 원본을 내려받고, 비밀번호를 한 번만 본다', async ({ page, browser }) => {
  test.setTimeout(120_000);
  const email = await signUp(page);
  const admin = await openAdmin(browser);
  await admin.goto(`/admin/members?email=${encodeURIComponent(email)}`);
  await expect(admin.getByText('1건 · 이름 가나다순')).toBeVisible();

  const masked = admin.waitForEvent('download');
  await button(admin, '가린 파일 내려받기').click();
  expect((await masked).suggestedFilename()).toMatch(/^회원목록_\d{8}_\d{4}\.xlsx$/);

  await button(admin, '원본 내려받기').click();
  const dialog = admin.getByRole('dialog', { name: '원본 내려받기' });
  await dialog.getByRole('button', { name: '원본 내려받기' }).click();
  await expect(dialog.getByText('내려받는 사유는 1~500자로 입력하십시오.')).toBeVisible();
  await dialog.getByLabel('내려받는 사유').fill('정산 확인');
  const original = admin.waitForEvent('download');
  await dialog.getByRole('button', { name: '원본 내려받기' }).click();
  const file = await original;
  expect(file.suggestedFilename()).toMatch(/^회원목록_원본_\d{8}_\d{4}\.xlsx$/);
  // 비밀번호를 건 엑셀 파일은 zip이 아니라 OLE 형식임
  expect((await readFile(await file.path())).subarray(0, 4).toString('hex')).toBe('d0cf11e0');

  const issued = admin.getByRole('dialog', { name: '파일 비밀번호' });
  await expect(issued.getByTestId('one-time-password')).toHaveText(/^\S{16}$/);
  await issued.getByRole('button', { name: '닫기' }).click();
  await expect(admin.getByTestId('one-time-password')).toHaveCount(0);
  await admin.context().close();
});

test('운영 담당에게는 원본 내려받기가 없다', async ({ page }) => {
  await mockOperatorLogin(page);
  await mockApi(
    page,
    '/api/admin/me',
    ok({
      id: 2,
      name: '이백오',
      email: 'operations@gachibook.example',
      roles: ['OPERATIONS'],
      otpEnrolled: true,
      menuGroups: ['BACKOFFICE'],
    }),
  );
  const empty = ok({ items: [], page: 1, size: 10, totalElements: 0, totalPages: 0 });
  await mockApi(page, '/api/admin/members', empty);
  await mockApi(page, '/api/admin/bookings', empty);
  for (const path of ['/admin/members', '/admin/bookings']) {
    await page.goto(path);
    await expect(button(page, '가린 파일 내려받기')).toBeDisabled();
    await expect(button(page, '원본 내려받기')).toHaveCount(0);
  }
});
