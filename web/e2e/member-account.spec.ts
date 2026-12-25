import { expect, test, type Page } from '@playwright/test';

import { newEmail, resetLink, signupCode } from './mailbox';

const PASSWORD = 'Gachi-e2e-1!';
const NEW_PASSWORD = 'Gachi-e2e-2!';

const button = (page: Page, name: string) => page.getByRole('button', { name, exact: true });

/** 가입 화면을 채우고 가입한다 */
async function fillSignup(page: Page, email: string) {
  await page.getByRole('textbox', { name: '이메일' }).fill(email);
  await button(page, '코드 받기').click();
  await page.getByRole('textbox', { name: '인증 코드' }).fill(await signupCode(email));
  await expect(page.getByText('이메일을 인증했어요.')).toBeVisible();
  await page.getByLabel(/^비밀번호(?! 확인)/).fill(PASSWORD);
  await page.getByLabel(/^비밀번호 확인/).fill(PASSWORD);
  await page.getByRole('textbox', { name: '이름' }).fill('김가치');
  await page.getByRole('textbox', { name: '연락처' }).fill('010-1234-5678');
  await expect(button(page, '가입하기')).toBeDisabled();
  for (const name of ['만 14세 이상이에요', '이용약관 동의', '개인정보 수집·이용 동의']) {
    await page.getByRole('checkbox', { name }).check();
  }
  await button(page, '가입하기').click();
}

async function signUp(page: Page): Promise<string> {
  const email = newEmail();
  await page.goto('/signup?next=%2Fme');
  await fillSignup(page, email);
  await expect(page).toHaveURL('/me');
  await expect(page.getByText(email)).toBeVisible();
  return email;
}

async function logIn(page: Page, email: string, password: string) {
  await page.getByRole('textbox', { name: '이메일' }).fill(email);
  await page.getByLabel('비밀번호').fill(password);
  await button(page, '로그인').click();
}

test('로그인이 필요한 화면에서 로그인 화면을 거쳐 가입하면 원래 화면으로 돌아온다', async ({ page }) => {
  await page.goto('/e2e/data?from=mail');
  await expect(page).toHaveURL('/login?next=%2Fe2e%2Fdata%3Ffrom%3Dmail');
  await page.getByRole('link', { name: '회원가입' }).click();
  await expect(page).toHaveURL('/signup?next=%2Fe2e%2Fdata%3Ffrom%3Dmail');
  const email = newEmail();
  await fillSignup(page, email);
  await expect(page).toHaveURL('/e2e/data?from=mail');

  // 로그인한 채 로그인 화면을 열면 원래 화면이나 첫 화면으로 보낸다
  await page.goto('/login?next=%2Fme');
  await expect(page).toHaveURL('/me');
  await expect(page.getByText(email)).toBeVisible();
  await page.goto('/signup');
  await expect(page).toHaveURL('/');

  // 접근 토큰만 사라지면 갱신해서 로그인을 이어 간다
  await page.context().clearCookies({ name: 'gb_member_access' });
  await page.goto('/me');
  await expect(page.getByText(email)).toBeVisible();
});

test('메일의 링크로 비밀번호를 다시 정하면 새 비밀번호로만 로그인되고, 링크는 한 번만 쓸 수 있다', async ({ page }) => {
  const email = await signUp(page);
  await page.goto('/password-reset');
  await page.getByRole('textbox', { name: '이메일' }).fill(email);
  await button(page, '재설정 링크 받기').click();
  await expect(page.getByText(/가입한 이메일이면 링크가 담긴 메일이 가요/)).toBeVisible();
  await expect(page.getByRole('button', { name: /^다시 받기/ })).toBeDisabled();

  const link = await resetLink(email);
  await page.goto(link);
  await page.getByLabel(/^새 비밀번호(?! 확인)/).fill(NEW_PASSWORD);
  await page.getByLabel(/^새 비밀번호 확인/).fill(NEW_PASSWORD);
  await button(page, '비밀번호 바꾸기').click();
  await expect(page).toHaveURL('/login');
  await expect(page.getByRole('status').getByText(/새 비밀번호로 로그인해 주세요/)).toBeVisible();

  await logIn(page, email, PASSWORD);
  await expect(page.getByText(/이메일이나 비밀번호가 맞지 않아요/)).toBeVisible();
  await logIn(page, email, NEW_PASSWORD);
  await expect(page).toHaveURL('/');

  await page.goto(link);
  await expect(page.getByRole('heading', { name: '이 링크는 쓸 수 없어요' })).toBeVisible();
  await page.getByRole('link', { name: '재설정 메일 다시 요청' }).click();
  await expect(page).toHaveURL('/password-reset');
  await page.goto('/password-reset/confirm');
  await expect(page.getByRole('heading', { name: '이 링크는 쓸 수 없어요' })).toBeVisible();
});

test('탈퇴하면 로그인 전 모습이 되고, 다시 로그인해 철회하면 되살아난다', async ({ page }) => {
  const email = await signUp(page);
  await button(page, '회원 탈퇴').click();
  const dialog = page.getByRole('dialog', { name: '탈퇴할까요?' });
  await expect(dialog.getByText(/에 개인정보를 삭제해요/)).toBeVisible();
  await button(page, '닫기').click();
  await expect(dialog).toBeHidden();
  await button(page, '회원 탈퇴').click();
  await dialog.getByRole('button', { name: '회원 탈퇴' }).click();

  await expect(page.getByText(/^탈퇴했어요\. .+ 탈퇴를 철회할 수 있어요\.$/)).toBeVisible();
  await expect(page.getByText(email)).toHaveCount(0);
  await page.getByRole('link', { name: '로그인' }).click();
  await logIn(page, email, PASSWORD);
  const cancel = page.getByRole('dialog', { name: '탈퇴를 철회할까요?' });
  await cancel.getByRole('button', { name: '닫기' }).click();
  await expect(page).toHaveURL('/login?next=%2Fme');

  await button(page, '로그인').click();
  await cancel.getByRole('button', { name: '탈퇴 철회' }).click();
  await expect(page).toHaveURL('/me');
  await expect(page.getByText(email)).toBeVisible();
});

test('내 정보는 양식을 하나만 펼치고, 고치던 양식을 닫을 때 묻는다', async ({ page, browser }) => {
  const email = await signUp(page);
  const other = await browser.newContext();
  const otherPage = await other.newPage();
  await otherPage.goto('/login?next=%2Fme');
  await logIn(otherPage, email, PASSWORD);
  await expect(otherPage.getByText(email)).toBeVisible();

  const name = page.getByRole('textbox', { name: '이름' });
  const leave = page.getByRole('dialog', { name: '이 화면에서 나갈까요?' });
  await button(page, '이름·연락처 바꾸기').click();
  await name.fill('이가치');
  await button(page, '비밀번호 바꾸기').click();
  await leave.getByRole('button', { name: '머무르기' }).click();
  await expect(name).toHaveValue('이가치');
  await page.getByRole('textbox', { name: '연락처' }).fill('011 123 4567');
  await button(page, '저장').click();
  await expect(page.getByRole('heading', { name: '이가치' })).toBeVisible();
  await expect(page.getByText('011-123-4567')).toBeVisible();
  await expect(name).toHaveCount(0);

  // 다른 기기에서 먼저 고쳤으면 입력을 남기고 최신 내용을 불러오게 한다
  await button(otherPage, '이름·연락처 바꾸기').click();
  await button(page, '이름·연락처 바꾸기').click();
  await otherPage.getByRole('textbox', { name: '이름' }).fill('박가치');
  await button(otherPage, '저장').click();
  await expect(otherPage.getByText('다른 사용자가 먼저 수정했어요.')).toBeVisible();
  await button(otherPage, '최신 내용 불러오기').click();
  await expect(otherPage.getByRole('textbox', { name: '이름' })).toHaveValue('이가치');

  await name.fill('버릴 이름');
  await button(page, '비밀번호 바꾸기').click();
  await leave.getByRole('button', { name: '나가기' }).click();
  await expect(name).toHaveCount(0);
  await page.getByLabel(/^현재 비밀번호/).fill('Wrong-e2e-1!');
  await page.getByLabel(/^새 비밀번호(?! 확인)/).fill(NEW_PASSWORD);
  await page.getByLabel(/^새 비밀번호 확인/).fill(NEW_PASSWORD);
  await page.locator('form').getByRole('button', { name: '비밀번호 바꾸기' }).click();
  await expect(page.getByLabel(/^현재 비밀번호/)).toHaveAttribute('aria-invalid', 'true');
  await page.getByLabel(/^현재 비밀번호/).fill(PASSWORD);
  await page.locator('form').getByRole('button', { name: '비밀번호 바꾸기' }).click();
  await expect(page.getByText('비밀번호를 바꾸고 다른 기기에서 로그아웃했어요.')).toBeVisible();

  await otherPage.reload();
  await expect(otherPage.getByRole('heading', { name: '로그인하고 예약을 관리해 보세요' })).toBeVisible();
  await other.close();

  await button(page, '로그아웃').click();
  await expect(page.getByRole('heading', { name: '로그인하고 예약을 관리해 보세요' })).toBeVisible();
  await page.reload();
  await expect(page.getByRole('heading', { name: '로그인하고 예약을 관리해 보세요' })).toBeVisible();
});

test('내 정보를 고치는 동안 로그인이 끝나면 입력을 남기고, 고친 것이 없으면 로그인 화면에 머문다', async ({ page }) => {
  await signUp(page);
  await button(page, '이름·연락처 바꾸기').click();
  const name = page.getByRole('textbox', { name: '이름' });
  const before = await name.inputValue();
  await name.fill('새이름');
  await page.context().clearCookies();
  await button(page, '저장').click();

  const dialog = page.getByRole('dialog', { name: '로그인이 끝났어요' });
  await dialog.getByRole('button', { name: '닫기' }).click();
  await expect(page).toHaveURL('/me');
  await expect(name).toHaveValue('새이름');

  // 전에 받아 둔 회원 정보를 보고 원래 화면으로 되돌려 보내지 않는지 확인
  await name.fill(before);
  await button(page, '저장').click();
  await expect(page.getByRole('textbox', { name: '이메일' })).toBeVisible();
  await expect(page).toHaveURL('/login?next=%2Fme');
});
