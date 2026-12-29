import { expect, test, type Page } from '@playwright/test';

import { newEmail, resetLink } from './mailbox';
import { button, fillSignup, logIn, PASSWORD, signUp } from './members';

const NEW_PASSWORD = 'Gachi-e2e-2!';

/** 휴대폰 폭에만 있는 회원 정보 수정(C-18)을 연다 */
async function openEdit(page: Page) {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.getByRole('link', { name: /김가치/ }).click();
  await expect(page).toHaveURL('/me/edit');
}

test('로그인이 필요한 화면에서 로그인 화면을 거쳐 가입하면 원래 화면으로 돌아온다', async ({ page }) => {
  await page.goto('/e2e/data?from=mail');
  await expect(page).toHaveURL('/login?next=%2Fe2e%2Fdata%3Ffrom%3Dmail');
  await page.getByRole('main').getByRole('link', { name: '회원가입' }).click();
  await expect(page).toHaveURL('/signup?next=%2Fe2e%2Fdata%3Ffrom%3Dmail');
  const email = newEmail();
  await fillSignup(page, email);
  await expect(page).toHaveURL('/e2e/data?from=mail');

  // 로그인한 채 로그인 화면을 열면 원래 화면이나 첫 화면으로 보낸다
  await page.goto('/login?next=%2Fme');
  await expect(page).toHaveURL('/me');
  await expect(page.getByText(email).first()).toBeVisible();
  await page.goto('/signup');
  await expect(page).toHaveURL('/');

  // 접근 토큰만 사라지면 갱신해서 로그인을 이어 간다
  await page.context().clearCookies({ name: 'gb_member_access' });
  await page.goto('/me');
  await expect(page.getByText(email).first()).toBeVisible();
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

test('문구를 입력해 탈퇴하면 홈으로 가고, 다시 로그인해 철회하면 되살아난다', async ({ page }) => {
  const email = await signUp(page);
  await openEdit(page);
  await button(page, '회원 탈퇴').click();
  const open = page.getByRole('button', { name: '회원 탈퇴', exact: true }).last();
  await open.click();
  const dialog = page.getByRole('dialog', { name: '탈퇴할까요?' });
  await expect(dialog.getByText(/에 개인정보를 삭제해요/)).toBeVisible();
  const phrase = dialog.getByRole('textbox');
  const confirm = dialog.getByRole('button', { name: '회원 탈퇴' });
  await phrase.fill('탈퇴하겠습니다');
  await expect(confirm).toBeEnabled();
  await dialog.getByRole('button', { name: '닫기' }).click();
  await expect(dialog).toBeHidden();

  // 창을 닫으면 입력을 지운다
  await open.click();
  await expect(phrase).toHaveValue('');
  await expect(confirm).toBeDisabled();
  await phrase.fill('탈퇴');
  await expect(confirm).toBeDisabled();
  await phrase.fill(' 탈퇴하겠습니다 ');
  await confirm.click();

  const done = page.getByRole('dialog', { name: '탈퇴했어요' });
  await expect(done.getByText(/에 개인정보를 삭제해요\. .+ 탈퇴를 철회할 수 있어요\.$/)).toBeVisible();
  await expect(page.getByText(email)).toHaveCount(0);
  await done.getByRole('button', { name: '닫기' }).click();
  await expect(page).toHaveURL('/');
  await page.goto('/me');
  await logIn(page, email, PASSWORD);
  const cancel = page.getByRole('dialog', { name: '탈퇴를 철회할까요?' });
  await cancel.getByRole('button', { name: '닫기' }).click();
  await expect(page).toHaveURL('/login?next=%2Fme');

  await button(page, '로그인').click();
  await cancel.getByRole('button', { name: '탈퇴 철회' }).click();
  await expect(page).toHaveURL('/me');
  await expect(page.getByText(email).first()).toBeVisible();
});

test('회원 정보 수정은 양식을 하나만 펼치고, 고치던 양식을 닫을 때 묻는다', async ({ page, browser }) => {
  const email = await signUp(page);
  const other = await browser.newContext();
  const otherPage = await other.newPage();
  await otherPage.goto('/login?next=%2Fme');
  await logIn(otherPage, email, PASSWORD);
  await expect(otherPage.getByText(email).first()).toBeVisible();
  await openEdit(page);
  await openEdit(otherPage);

  const name = page.getByRole('textbox', { name: '이름' });
  const leave = page.getByRole('dialog', { name: '이 화면에서 나갈까요?' });
  await button(page, '이름·연락처 바꾸기').click();
  await name.fill('이가치');
  await button(page, '비밀번호 바꾸기').click();
  await leave.getByRole('button', { name: '머무르기' }).click();
  await expect(name).toHaveValue('이가치');
  await page.getByRole('textbox', { name: '연락처' }).fill('011 123 4567');
  await button(page, '저장').click();
  await expect(page.getByRole('definition').filter({ hasText: '이가치' })).toBeVisible();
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
  await expect(otherPage).toHaveURL('/login?next=%2Fme%2Fedit');
  await other.close();
});

test('넓은 화면은 내 정보에서 창으로 바꾸고, 고치던 창을 닫을 때 묻는다', async ({ page }) => {
  await signUp(page);
  // 휴대폰 폭의 주소로 들어와도 내 정보가 열린다
  await page.goto('/me/edit');
  await expect(page).toHaveURL('/me');

  const open = button(page, '기본 정보 바꾸기');
  const dialog = page.getByRole('dialog', { name: '기본 정보 바꾸기' });
  const leave = page.getByRole('dialog', { name: '이 화면에서 나갈까요?' });
  await open.click();
  await dialog.getByRole('textbox', { name: '이름' }).fill('이가치');
  await page.keyboard.press('Escape');
  await leave.getByRole('button', { name: '머무르기' }).click();
  await expect(dialog.getByRole('textbox', { name: '이름' })).toHaveValue('이가치');
  // 창 바깥을 눌러도 닫으려는 것으로 본다
  await page.mouse.click(5, 5);
  await leave.getByRole('button', { name: '나가기' }).click();
  await expect(dialog).toBeHidden();
  await expect(open).toBeFocused();

  await open.click();
  await expect(dialog.getByRole('textbox', { name: '이름' })).toHaveValue('김가치');
  await dialog.getByRole('textbox', { name: '이름' }).fill('이가치');
  await button(page, '저장').click();
  await expect(dialog).toBeHidden();
  await expect(page.getByRole('definition').filter({ hasText: '이가치' })).toBeVisible();

  await button(page, '회원 탈퇴').click();
  await expect(page.getByRole('dialog', { name: '탈퇴할까요?' })).toBeVisible();
});

test('로그아웃은 확인한 뒤 홈으로 가고, 그 뒤 내 정보와 내 예약은 로그인 화면을 거친다', async ({ page }) => {
  await signUp(page);
  await button(page, '로그아웃').click();
  const dialog = page.getByRole('dialog', { name: '로그아웃할까요?' });
  await dialog.getByRole('button', { name: '닫기' }).click();
  await expect(page).toHaveURL('/me');
  await button(page, '로그아웃').click();
  await dialog.getByRole('button', { name: '로그아웃' }).click();
  await expect(page).toHaveURL('/');
  await expect(page.getByText('로그아웃했어요.')).toBeVisible();

  // 넓은 화면은 로그인 전에 두 메뉴를 보이지 않으므로 휴대폰 폭의 하단 탭으로 확인
  await page.setViewportSize({ width: 375, height: 812 });
  for (const [name, path] of [
    ['내 정보', '/login?next=%2Fme'],
    ['내 예약', '/login?next=%2Fbookings'],
  ]) {
    await page.getByRole('link', { name }).click();
    await expect(page).toHaveURL(path);
    // 뒤로 가면 로그인 화면이 다시 열리지 않고 보던 화면이 나온다
    await page.goBack();
    await expect(page).toHaveURL('/');
  }
});

test('휴대폰 폭에서 제목은 가운데, 로그인은 제목 줄 없이 가운데, 로그아웃은 하단 탭 위에 있다', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await page.goto('/settings');
  await expect(page.getByRole('radio', { name: '다크' })).toBeVisible();
  const center = async (locator: ReturnType<Page['locator']>) => {
    const box = (await locator.boundingBox())!;
    return { x: box.x + box.width / 2, y: box.y + box.height / 2, bottom: box.y + box.height };
  };
  expect(Math.abs((await center(page.getByRole('heading', { name: '설정', level: 1 }))).x - 187.5)).toBeLessThan(2);

  await page.goto('/login');
  await expect(button(page, '로그인')).toBeVisible();
  // 이메일부터 버튼까지가 화면 가운데에 걸쳐 있는지 확인
  expect((await center(page.getByRole('textbox', { name: '이메일' }))).y).toBeGreaterThan(250);
  expect((await center(button(page, '로그인'))).bottom).toBeLessThan(812 - 150);
  await page.goto('/password-reset');
  expect((await center(page.getByRole('textbox', { name: '이메일' }))).y).toBeGreaterThan(250);

  await signUp(page);
  const tabs = (await page.getByRole('navigation', { name: '하단 탭' }).boundingBox())!;
  const gap = tabs.y - (await center(button(page, '로그아웃'))).bottom;
  expect(gap).toBeGreaterThan(0);
  expect(gap).toBeLessThan(48);
});

test('회원 정보를 고치는 동안 로그인이 끝나면 입력을 남기고, 고친 것이 없으면 로그인 화면에 머문다', async ({ page }) => {
  await signUp(page);
  await openEdit(page);
  await button(page, '이름·연락처 바꾸기').click();
  const name = page.getByRole('textbox', { name: '이름' });
  const before = await name.inputValue();
  await name.fill('새이름');
  await page.context().clearCookies();
  await button(page, '저장').click();

  const dialog = page.getByRole('dialog', { name: '로그인이 끝났어요' });
  await dialog.getByRole('button', { name: '닫기' }).click();
  await expect(page).toHaveURL('/me/edit');
  await expect(name).toHaveValue('새이름');

  // 전에 받아 둔 회원 정보를 보고 원래 화면으로 되돌려 보내지 않는지 확인
  await name.fill(before);
  await button(page, '저장').click();
  await expect(page.getByRole('textbox', { name: '이메일' })).toBeVisible();
  await expect(page).toHaveURL('/login?next=%2Fme%2Fedit');
});
