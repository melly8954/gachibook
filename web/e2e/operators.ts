import { expect, type Browser, type Page } from '@playwright/test';

import { Authenticator } from './totp';

/** 처음 로그인을 마친 운영자의 비밀번호 */
export const PASSWORD = 'Gachi-e2e-2026!';

export async function enterPassword(page: Page, email: string, password: string) {
  await page.getByRole('textbox', { name: '이메일' }).fill(email);
  await page.getByLabel('비밀번호').fill(password);
  await page.getByRole('button', { name: '다음' }).click();
}

/** 비밀번호 변경과 OTP 등록까지 마친다 */
export async function finishFirstLogin(page: Page, tempPassword: string): Promise<Authenticator> {
  await expect(page.getByRole('heading', { name: '비밀번호 변경' })).toBeVisible();
  await expect(page.getByRole('navigation')).toHaveCount(0);
  await expect(page.getByRole('link', { name: '내 계정' })).toHaveCount(0);
  await page.getByLabel('현재 비밀번호').fill(tempPassword);
  await page.getByLabel(/^새 비밀번호(?! 확인)/).fill(PASSWORD);
  await page.getByLabel('새 비밀번호 확인').fill(PASSWORD);
  await page.getByRole('button', { name: '비밀번호 변경' }).click();

  await expect(page.getByRole('img', { name: 'QR 코드' })).toBeVisible();
  const authenticator = new Authenticator(await page.getByTestId('otp-manual-key').innerText());
  await page.getByRole('textbox', { name: '인증 코드' }).fill(await authenticator.nextCode());
  await page.getByRole('button', { name: '등록' }).click();
  return authenticator;
}

/** 최고 관리자가 계정을 만들고, 그 계정으로 처음 로그인을 마친 화면을 연다 */
export async function openAs(browser: Browser, admin: Page, name: string, role: string): Promise<Page> {
  const email = `${encodeURIComponent(name).replaceAll('%', '').toLowerCase()}@gachibook.example`;
  await admin.goto('/admin/operators/new');
  await admin.getByRole('checkbox', { name: role }).check();
  await admin.getByRole('textbox', { name: '이름' }).fill(name);
  await admin.getByRole('textbox', { name: '이메일' }).fill(email);
  await admin.getByRole('button', { name: '계정 만들기' }).click();
  const tempPassword = await admin.getByTestId('one-time-password').innerText();
  await admin.getByRole('dialog', { name: '임시 비밀번호' }).getByRole('button', { name: '닫기' }).click();

  const page = await (await browser.newContext()).newPage();
  await page.goto('/admin/login');
  await enterPassword(page, email, tempPassword);
  await finishFirstLogin(page, tempPassword);
  await expect(page).toHaveURL('/admin');
  return page;
}
