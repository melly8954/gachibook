import { expect, type Page } from '@playwright/test';

import { newEmail, signupCode } from './mailbox';

export const PASSWORD = 'Gachi-e2e-1!';

export const button = (page: Page, name: string) => page.getByRole('button', { name, exact: true });

/** 가입 화면을 채우고 가입한다 */
export async function fillSignup(page: Page, email: string) {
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

/** 새 이메일로 가입해 내 정보 화면을 연다 */
export async function signUp(page: Page): Promise<string> {
  const email = newEmail();
  await page.goto('/signup?next=%2Fme');
  await fillSignup(page, email);
  await expect(page).toHaveURL('/me');
  // 넓은 화면의 내 정보는 프로필과 기본 정보에 이메일을 두 번 보임
  await expect(page.getByText(email).first()).toBeVisible();
  return email;
}

export async function logIn(page: Page, email: string, password: string) {
  await page.getByRole('textbox', { name: '이메일' }).fill(email);
  await page.getByLabel('비밀번호').fill(password);
  await button(page, '로그인').click();
}

/** 올릴 수 있는 작은 PNG 사진 */
export async function pngFile(page: Page, name: string) {
  const picture = await page.evaluate(() => {
    const canvas = document.createElement('canvas');
    canvas.width = 40;
    canvas.height = 40;
    canvas.getContext('2d')?.fillRect(0, 0, 40, 40);
    return canvas.toDataURL('image/png').split(',')[1];
  });
  return { name, mimeType: 'image/png', buffer: Buffer.from(picture, 'base64') };
}
