import { expect, test, type Page } from '@playwright/test';

import { BOOTSTRAP_ADMIN } from './realServer';
import { Authenticator } from './totp';

// 최초 계정의 처음 로그인은 서버를 새로 띄워야 되돌아가므로 다시 시도하지 않음
test.describe.configure({ mode: 'serial', retries: 0 });

const PASSWORD = 'Gachi-e2e-2026!';
const BOTH = { name: '김겸직', email: 'both@gachibook.example' };

async function enterPassword(page: Page, email: string, password: string) {
  await page.getByRole('textbox', { name: '이메일' }).fill(email);
  await page.getByLabel('비밀번호').fill(password);
  await page.getByRole('button', { name: '다음' }).click();
}

/** 비밀번호 변경과 OTP 등록까지 마친다 */
async function finishFirstLogin(page: Page, tempPassword: string): Promise<Authenticator> {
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

test('겸직 계정을 만들고, 그 계정이 처음 로그인을 마치면 운영자 계정 화면은 볼 수 없다', async ({ page, browser }) => {
  // 코드의 다음 칸을 기다릴 수 있음
  test.setTimeout(120_000);

  await page.goto('/admin/operators');
  await expect(page).toHaveURL('/admin/login?next=%2Fadmin%2Foperators');
  await enterPassword(page, BOOTSTRAP_ADMIN.email, BOOTSTRAP_ADMIN.password);
  await finishFirstLogin(page, BOOTSTRAP_ADMIN.password);

  // 모든 단계를 지난 뒤 처음 열려던 화면으로 간다
  await expect(page).toHaveURL('/admin/operators');
  await page.getByRole('link', { name: '계정 만들기' }).click();
  await expect(page.getByRole('heading', { name: '운영자 계정 만들기' })).toBeVisible();
  await page.getByRole('checkbox', { name: '최고 관리자' }).check();
  await expect(page.getByRole('checkbox', { name: '운영 담당' })).toBeDisabled();
  await page.getByRole('checkbox', { name: '최고 관리자' }).uncheck();
  await page.getByRole('checkbox', { name: '운영 담당' }).check();
  await page.getByRole('checkbox', { name: '콘텐츠 담당' }).check();
  await page.getByRole('textbox', { name: '이름' }).fill(BOTH.name);
  await page.getByRole('textbox', { name: '이메일' }).fill(BOTH.email);
  await page.getByRole('button', { name: '계정 만들기' }).click();

  const dialog = page.getByRole('dialog', { name: '임시 비밀번호' });
  const tempPassword = await dialog.getByTestId('temp-password').innerText();
  await dialog.getByRole('button', { name: '닫기' }).click();
  await expect(page.getByRole('heading', { name: BOTH.name })).toBeVisible();
  await expect(page.getByText(tempPassword)).toHaveCount(0);

  const context = await browser.newContext();
  const both = await context.newPage();
  await both.goto('/admin/login');
  await enterPassword(both, BOTH.email, tempPassword);
  const authenticator = await finishFirstLogin(both, tempPassword);
  await expect(both).toHaveURL('/admin');
  await expect(both.getByRole('banner').getByText('운영 담당, 콘텐츠 담당')).toBeVisible();
  await expect(both.getByRole('link', { name: '대시보드' })).toBeVisible();
  await expect(both.getByRole('link', { name: '운영자 계정' })).toHaveCount(0);

  await both.goto('/admin/operators');
  await expect(both.getByRole('heading', { name: '권한이 없는 메뉴입니다' })).toBeVisible();

  // 로그인이 만료되면 다시 로그인한 뒤 원래 화면으로 돌아온다 (001 FR-009)
  await both.goto('/admin/account');
  await expect(both.getByText(BOTH.email)).toBeVisible();
  await context.clearCookies({ name: /^gb_operator_/ });
  await both.reload();
  await expect(both).toHaveURL('/admin/login?next=%2Fadmin%2Faccount');
  await enterPassword(both, BOTH.email, PASSWORD);
  await both.getByRole('button', { name: '다른 계정으로 로그인' }).click();
  await enterPassword(both, BOTH.email, PASSWORD);
  await both.getByRole('textbox', { name: '인증 코드' }).fill(await authenticator.nextCode());
  await both.getByRole('button', { name: '로그인', exact: true }).click();
  await expect(both).toHaveURL('/admin/account');
  await expect(both.getByText(BOTH.email)).toBeVisible();
  await context.close();
});
