import { expect, test, type Page } from '@playwright/test';

import { fail, mockApi, mockHostLogin } from './mockApi';

const background = (page: Page) => page.evaluate(() => getComputedStyle(document.body).backgroundColor);
const LIGHT = 'rgb(255, 255, 255)';
const DARK = 'rgb(22, 20, 28)';

const setTheme = (page: Page, value: string) =>
  page.context().addCookies([{ name: 'gb_theme', value, url: 'http://localhost:3100' }]);

test.describe('로그인 입구', () => {
  // 회원 로그인으로 관리자 API를 부르면 서버가 401로 답한다 (001 api-common 1장)
  for (const [area, api, login, heading] of [
    ['/admin', '/api/admin', '/admin/login', '로그인'],
    ['/host', '/api/host', '/host/login', '로그인'],
    ['', '/api', '/login', '로그인'],
  ]) {
    test(`${area || '/'} 화면에서 401이면 ${login}으로 원래 주소를 담아 보낸다`, async ({ page }) => {
      await mockHostLogin(page);
      await mockApi(page, `${api}/e2e/data`, fail(401, 'UNAUTHENTICATED'));
      await page.goto(`${area}/e2e/data?people=2`);

      await expect(page).toHaveURL(`${login}?next=${encodeURIComponent(`${area}/e2e/data?people=2`)}`);
      await expect(page.getByRole('heading', { name: heading, exact: true })).toBeVisible();
    });
  }

  test('관리자 콘솔 로그인 화면에는 메뉴가 없다', async ({ page }) => {
    await page.goto('/admin/login');
    await expect(page.getByRole('navigation')).toHaveCount(0);
  });

  test('손님 웹과 호스트 센터에는 관리자 콘솔 링크가 없다', async ({ page }) => {
    await mockHostLogin(page);
    for (const path of ['/', '/login', '/host', '/host/login']) {
      await page.goto(path);
      await expect(page.locator('a[href^="/admin"]')).toHaveCount(0);
    }
  });
});

test.describe('화면 모드', () => {
  test('다크를 고른 브라우저는 자바스크립트가 돌기 전부터 다크다', async ({ browser }) => {
    const context = await browser.newContext({ javaScriptEnabled: false });
    const page = await context.newPage();
    await setTheme(page, 'dark');
    await page.goto('/');
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
    await context.close();
  });

  test('호스트 센터와 관리자 콘솔은 늘 라이트다', async ({ page }) => {
    await page.emulateMedia({ colorScheme: 'dark' });
    await setTheme(page, 'dark');
    await page.goto('/');
    expect(await background(page)).toBe(DARK);
    for (const path of ['/host/login', '/admin/login']) {
      await page.goto(path);
      expect(await background(page)).toBe(LIGHT);
    }
  });

  test('처음에는 기기 설정을 따르고 기기 설정이 바뀌면 함께 바뀐다', async ({ page }) => {
    await page.emulateMedia({ colorScheme: 'dark' });
    await page.goto('/');
    expect(await background(page)).toBe(DARK);
    await page.emulateMedia({ colorScheme: 'light' });
    await expect.poll(() => background(page)).toBe(LIGHT);
  });

  test('고른 모드는 새로고침해도 남는다', async ({ page }) => {
    await page.goto('/e2e/theme');
    await expect(page.getByRole('radio', { name: '시스템' })).toBeChecked();
    await page.getByText('다크', { exact: true }).click();
    expect(await background(page)).toBe(DARK);
    await page.reload();
    expect(await background(page)).toBe(DARK);
    await expect(page.getByRole('radio', { name: '다크' })).toBeChecked();
  });
});

test('휴대폰 폭은 하단 탭, 넓은 화면은 상단 메뉴를 쓴다', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/');
  await expect(page.getByRole('navigation', { name: '하단 탭' })).toBeVisible();
  await expect(page.getByRole('navigation', { name: '주 메뉴' })).toBeHidden();
  await page.goto('/login');
  await expect(page.getByRole('navigation', { name: '하단 탭' })).toBeHidden();
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto('/');
  await expect(page.getByRole('navigation', { name: '하단 탭' })).toBeHidden();
  await expect(page.getByRole('navigation', { name: '주 메뉴' })).toBeVisible();
});
