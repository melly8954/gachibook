import { expect, test, type Browser, type BrowserContext, type Page } from '@playwright/test';

import { ADMIN_LOGIN, BOOTSTRAP_ADMIN } from './realServer';
import { Authenticator } from './totp';

// 최초 계정의 처음 로그인은 서버를 새로 띄워야 되돌아가므로 다시 시도하지 않음
test.describe.configure({ mode: 'serial', retries: 0 });

const PASSWORD = 'Gachi-e2e-2026!';
// 최초 계정은 한 번만 처음 로그인을 할 수 있어, 그 로그인을 다음 테스트가 이어 씀
let adminLogin: Awaited<ReturnType<BrowserContext['storageState']>>;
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
  const tempPassword = await dialog.getByTestId('one-time-password').innerText();
  await dialog.getByRole('button', { name: '닫기' }).click();
  await expect(page.getByRole('heading', { name: BOTH.name })).toBeVisible();
  await expect(page.getByText(tempPassword)).toHaveCount(0);

  adminLogin = await page.context().storageState({ path: ADMIN_LOGIN });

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

/** 최고 관리자가 계정을 만들고, 그 계정으로 처음 로그인을 마친 화면을 연다 */
async function openAs(browser: Browser, admin: Page, name: string, role: string): Promise<Page> {
  const email = `${encodeURIComponent(name).replaceAll('%', '').toLowerCase()}@gachibook.example`;
  await admin.goto('/admin/operators/new');
  await admin.getByRole('checkbox', { name: role }).check();
  await admin.getByRole('textbox', { name: '이름' }).fill(name);
  await admin.getByRole('textbox', { name: '이메일' }).fill(email);
  await admin.getByRole('button', { name: '계정 만들기' }).click();
  const tempPassword = await admin.getByTestId('one-time-password').innerText();

  const page = await (await browser.newContext()).newPage();
  await page.goto('/admin/login');
  await enterPassword(page, email, tempPassword);
  await finishFirstLogin(page, tempPassword);
  await expect(page).toHaveURL('/admin');
  return page;
}

// 003 T061: 카테고리, 약관, 가격 구간은 콘텐츠 담당의 화면 (002 FR-001)
test('콘텐츠 담당은 CMS 화면을 쓰고, 운영 담당은 볼 수 없다', async ({ browser }) => {
  test.setTimeout(120_000);
  const admin = await (await browser.newContext({ storageState: adminLogin })).newPage();
  const content = await openAs(browser, admin, '김콘텐', '콘텐츠 담당');
  const menu = content.getByRole('navigation', { name: /메뉴/ });
  await expect(menu.getByRole('link')).toHaveText(['대시보드', '카테고리', '배너', '추천 프로그램', '공지', '약관', '가격 구간']);

  await menu.getByRole('link', { name: '카테고리' }).click();
  await expect(content.getByTestId('row-name')).toHaveText(['공예', '요리', '베이킹', '드로잉·미술']);
  await content.getByRole('button', { name: '카테고리 추가' }).click();
  await content.getByRole('textbox', { name: '이름' }).fill('원예');
  await content.getByRole('radio').first().check({ force: true });
  await content.getByRole('button', { name: '저장' }).click();
  await expect(content.getByTestId('row-name').last()).toHaveText('원예');

  await menu.getByRole('link', { name: '가격 구간' }).click();
  await expect(content.getByTestId('row-name')).toHaveCount(5);

  await menu.getByRole('link', { name: '약관' }).click();
  await content.getByRole('link', { name: 'v1' }).click();
  await expect(content.getByRole('heading', { name: '이용약관 v1' })).toBeVisible();
  const detailPath = new URL(content.url()).pathname;
  await content.getByRole('link', { name: '목록' }).click();
  await content.getByRole('link', { name: '새 버전 등록' }).click();
  await content.getByRole('textbox', { name: '본문' }).fill('# 새 이용약관');
  const date = content.getByLabel('시행일');
  await date.fill((await date.getAttribute('min')) ?? '');
  await content.getByRole('button', { name: '등록' }).click();
  await expect(content.getByRole('row').filter({ hasText: 'v2' })).toContainText('시행 예정');

  await content.getByRole('link', { name: 'v2' }).click();
  await content.getByRole('link', { name: '수정' }).click();
  await content.getByRole('textbox', { name: '본문' }).fill('# 고친 이용약관');
  await content.getByRole('button', { name: '저장' }).click();
  await expect(content.getByRole('heading', { name: '이용약관 v2', exact: true })).toBeVisible();

  // 로그인하지 않은 손님에게 바로 보임 (003 SC-001)
  const customer = await (await browser.newContext()).newPage();
  await customer.goto('/terms/service?version=upcoming');
  await expect(customer.getByRole('heading', { name: '고친 이용약관' })).toBeVisible();

  await content.getByRole('button', { name: '삭제' }).click();
  await content.getByRole('dialog').getByRole('button', { name: '삭제' }).click();
  await expect(content.getByRole('link', { name: 'v1' })).toBeVisible();
  await expect(content.getByRole('link', { name: 'v2' })).toHaveCount(0);

  const operations = await openAs(browser, admin, '이백오', '운영 담당');
  await expect(operations.getByRole('navigation', { name: /메뉴/ }).getByRole('link')).toHaveText([
    '대시보드',
    '입점 신청',
    '호스트',
    '회원',
    '프로그램',
    '예약',
  ]);
  const forbidden = [
    '/admin/categories',
    '/admin/price-ranges',
    '/admin/terms',
    '/admin/terms/new',
    detailPath,
    '/admin/operators',
    '/admin/operators/new',
  ];
  for (const path of forbidden) {
    await operations.goto(path);
    await expect(operations.getByRole('heading', { name: '권한이 없는 메뉴입니다' }), path).toBeVisible();
  }
});
