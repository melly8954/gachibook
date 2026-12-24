import { expect, test, type Page } from '@playwright/test';

import { mockApi, ok } from './mockApi';

const version = (versionNo: number, effectiveDate: string, body: string) => ({
  id: versionNo,
  versionNo,
  effectiveDate,
  body,
});

const kinds = (page: Page) => page.getByRole('navigation', { name: '약관 종류' });
const versions = (page: Page) => page.getByRole('navigation', { name: '버전' });

test.beforeEach(async ({ page }) => {
  await mockApi(
    page,
    '/api/terms/TERMS_OF_SERVICE',
    ok({
      type: 'TERMS_OF_SERVICE',
      current: version(2, '2026-11-01', '# 가치북 이용약관\n\n지금 내용'),
      upcoming: version(3, '2027-01-15', '# 가치북 이용약관\n\n바뀔 내용'),
    }),
  );
  await mockApi(
    page,
    '/api/terms/PRIVACY_POLICY',
    ok({
      type: 'PRIVACY_POLICY',
      current: version(
        1,
        '2026-12-24',
        [
          '# 개인정보처리방침',
          '## 수집 항목',
          '| 항목 | 목적 | 보관 기간 | 근거 | 받는 곳 | 비고 |\n|---|---|---|---|---|---|\n| 이메일 | 로그인과 회원 확인 | 탈퇴 7일 뒤 삭제 | 동의 | 없음 | 필수 |',
          '1. 첫째\n2. 둘째',
          '[문의 메일](mailto:help@example.com) [위험](javascript:window.hacked=1) <script>window.hacked=1</script>',
          '<img src=x onerror="window.hacked=1">',
        ].join('\n\n'),
      ),
      upcoming: null,
    }),
  );
});

test('로그인하지 않고 종류를 바꾸면 본문과 시행일이 바뀐다', async ({ page }) => {
  await page.goto('/terms/service');
  await expect(page.getByRole('heading', { name: '가치북 이용약관' })).toBeVisible();
  await expect(page.getByText('버전 2')).toBeVisible();
  await expect(page.getByText('2026년 11월 1일부터 시행 중이에요.')).toBeVisible();

  await kinds(page).getByRole('link', { name: '개인정보처리방침' }).click();
  await expect(page).toHaveURL('/terms/privacy-policy');
  await expect(page.getByRole('heading', { name: '개인정보처리방침', exact: true })).toBeVisible();
  await expect(page.getByText('2026년 12월 24일부터 시행 중이에요.')).toBeVisible();
  await expect(kinds(page).getByRole('link', { name: '개인정보처리방침' })).toHaveAttribute('aria-current', 'page');
  await expect(page.getByText('지금 내용')).toHaveCount(0);
});

test('시행 예정 버전이 있으면 시행일을 알리고 그 본문으로 바꿔 본다', async ({ page }) => {
  await page.goto('/terms/service');
  await expect(page.getByText('바뀐 내용은 2027년 1월 15일에 시행돼요.')).toBeVisible();
  await versions(page).getByRole('link', { name: '시행 예정' }).click();
  await expect(page).toHaveURL('/terms/service?version=upcoming');
  await expect(page.getByText('바뀔 내용')).toBeVisible();
  await expect(page.getByText('버전 3')).toBeVisible();
  await expect(page.getByText('2027년 1월 15일부터 시행돼요.')).toBeVisible();

  await page.reload();
  await expect(page.getByText('바뀔 내용')).toBeVisible();
  await versions(page).getByRole('link', { name: '현재' }).click();
  await expect(page.getByText('지금 내용')).toBeVisible();
});

test('시행 예정 버전이 없으면 주소로 열어도 현재 버전을 보인다', async ({ page }) => {
  await page.goto('/terms/privacy-policy?version=upcoming');
  await expect(page.getByText('2026년 12월 24일부터 시행 중이에요.')).toBeVisible();
  await expect(versions(page)).toHaveCount(0);
});

test('종류와 버전을 바꿔 본 뒤에도 뒤로 가기 한 번으로 나간다', async ({ page }) => {
  await page.goto('/login');
  await page.goto('/terms/service');
  await versions(page).getByRole('link', { name: '시행 예정' }).click();
  await expect(page.getByText('바뀔 내용')).toBeVisible();
  await kinds(page).getByRole('link', { name: '개인정보처리방침' }).click();
  await expect(page).toHaveURL('/terms/privacy-policy');
  await page.goBack();
  await expect(page).toHaveURL('/login');
});

test('/terms는 이용약관을, 없는 종류는 E-01을 보인다', async ({ page }) => {
  await page.goto('/terms');
  await expect(page).toHaveURL('/terms/service');
  await expect(page.getByText('지금 내용')).toBeVisible();

  await page.goto('/terms/none');
  await expect(page.getByRole('heading', { name: '페이지를 찾을 수 없어요' })).toBeVisible();
});

test('정해진 서식만 그리고, 휴대폰 폭에서 넓은 표는 표만 가로로 스크롤한다', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 740 });
  await page.goto('/terms/privacy-policy');
  await expect(page.getByRole('columnheader', { name: '보관 기간' })).toBeVisible();
  await expect(page.getByRole('listitem').filter({ hasText: '둘째' })).toBeVisible();
  await expect(page.getByRole('link', { name: '문의 메일' })).toHaveAttribute('href', 'mailto:help@example.com');
  await expect(page.getByText('위험')).toBeVisible();
  await expect(page.getByRole('link', { name: '위험' })).toHaveCount(0);
  await expect(page.locator('main img, main script')).toHaveCount(0);
  expect(await page.evaluate(() => 'hacked' in window)).toBe(false);

  const box = page.getByRole('region', { name: '표' });
  expect(await box.evaluate((element) => element.scrollWidth > element.clientWidth)).toBe(true);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
});
