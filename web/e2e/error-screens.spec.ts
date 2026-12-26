import { expect, test } from '@playwright/test';

import { fail, mockApi, mockHostLogin, mockOperatorLogin, ok } from './mockApi';

const AREAS = [
  { name: '손님 웹', base: '', api: '/api', home: '/', homeLabel: '홈으로', forbidden: '볼 수 없는 화면이에요', frame: '가치북' },
  { name: '호스트 센터', base: '/host', api: '/api/host', home: '/host', homeLabel: '첫 화면으로', forbidden: '볼 수 없는 화면이에요', frame: '가치북 호스트 센터' },
  { name: '관리자 콘솔', base: '/admin', api: '/api/admin', home: '/admin', homeLabel: '대시보드로', forbidden: '권한이 없는 메뉴입니다', frame: '가치북 관리자 콘솔' },
];

test.beforeEach(async ({ page }) => {
  await mockOperatorLogin(page);
  await mockHostLogin(page);
});

for (const area of AREAS) {
  test.describe(area.name, () => {
    test('없는 주소는 영역 안에서 찾을 수 없음을 보인다', async ({ page }) => {
      const response = await page.goto(`${area.base}/none/deep`);

      expect(response?.status()).toBe(404);
      await expect(page.getByRole('heading', { name: '페이지를 찾을 수 없' })).toBeVisible();
      await expect(page.getByRole('banner').getByText(area.frame, { exact: true })).toBeVisible();
      await expect(page).toHaveURL(`${area.base}/none/deep`);
      await page.getByRole('link', { name: area.homeLabel }).click();
      await expect(page).toHaveURL(area.home);
    });

    test('403은 권한 없음, 이전 화면으로 돌아갈 수 있다', async ({ page }) => {
      await mockApi(page, `${area.api}/e2e/data`, fail(403, 'FORBIDDEN'));
      await page.goto(area.home);
      await page.goto(`${area.base}/e2e/data`);

      await expect(page.getByRole('heading', { name: area.forbidden })).toBeVisible();
      await expect(page.getByRole('banner').getByText(area.frame, { exact: true })).toBeVisible();
      await page.getByRole('button', { name: '이전 화면' }).click();
      await expect(page).toHaveURL(area.home);
    });

    test('500은 일시 오류, 다시 시도하면 내용이 보인다', async ({ page }) => {
      await mockApi(page, `${area.api}/e2e/data`, fail(500, 'TEMPORARY_ERROR'), ok('불러온 내용'));
      await page.goto(`${area.base}/e2e/data`);

      await expect(page.getByRole('heading', { name: '잠시 문제가 생겼' })).toBeVisible();
      await expect(page.getByRole('banner').getByText(area.frame, { exact: true })).toBeVisible();
      await expect(page.getByRole('link', { name: area.homeLabel })).toBeVisible();
      await page.getByRole('button', { name: '다시 시도' }).click();
      await expect(page.getByText('불러온 내용')).toBeVisible();
    });
  });
}

test('API 404는 찾을 수 없음이다', async ({ page }) => {
  await mockApi(page, '/api/e2e/data', fail(404, 'NOT_FOUND'));
  await page.goto('/e2e/data');
  await expect(page.getByRole('heading', { name: '페이지를 찾을 수 없' })).toBeVisible();
});

test('응답을 받지 못하면 일시 오류다', async ({ page }) => {
  await page.route('**/api/e2e/data', (route) => route.abort());
  await page.goto('/e2e/data');
  await expect(page.getByRole('heading', { name: '잠시 문제가 생겼' })).toBeVisible();
});

test('화면을 그리다 난 오류도 영역 안에서 일시 오류를 보인다', async ({ page }) => {
  await mockApi(page, '/api/admin/e2e/data', ok('render-error'));
  await page.goto('/admin/e2e/data');
  await expect(page.getByRole('heading', { name: '잠시 문제가 생겼' })).toBeVisible();
  await expect(page.getByRole('banner').getByText('가치북 관리자 콘솔', { exact: true })).toBeVisible();
});
