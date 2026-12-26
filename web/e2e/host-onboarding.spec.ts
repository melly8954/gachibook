import { randomUUID } from 'node:crypto';

import { expect, test, type Browser, type Page } from '@playwright/test';

import { button, logIn, PASSWORD, signUp } from './members';
import { ADMIN_LOGIN } from './realServer';

const APPLICATION = '/me/host-application';

/** 다른 테스트와 겹치지 않는 활동명 */
const newActivityName = () => `공방 ${randomUUID().slice(0, 8)}`;

/** 처음 로그인을 마친 최고 관리자의 화면 */
const openAdmin = async (browser: Browser) => (await browser.newContext({ storageState: ADMIN_LOGIN })).newPage();

/** 입점 신청 양식을 채워 신청한다 */
async function apply(page: Page, activityName: string) {
  await page.goto(APPLICATION);
  await page.getByRole('textbox', { name: '활동명' }).fill(activityName);
  await page.getByRole('textbox', { name: '소개' }).fill('도자기 공방이에요.');
  await page.getByRole('textbox', { name: '연락처' }).fill('02-123-4567');
  await button(page, '신청하기').click();
  await expect(page.getByRole('heading', { name: '심사 중이에요' })).toBeVisible();
}

/** 심사 목록에서 그 활동명의 신청을 연다 */
async function openReview(admin: Page, activityName: string) {
  await admin.goto(`/admin/host-reviews?activityName=${encodeURIComponent(activityName)}`);
  await admin.getByRole('link', { name: activityName, exact: true }).click();
  await expect(admin.getByRole('heading', { name: '입점 신청 상세' })).toBeVisible();
}

async function approve(admin: Page, activityName: string) {
  await openReview(admin, activityName);
  await button(admin, '승인').click();
  await expect(admin.getByText('입점 신청을 승인했습니다.')).toBeVisible();
}

test('신청, 반려, 다시 신청, 승인을 거쳐 다시 로그인하지 않고 호스트 센터에 들어간다', async ({ page, browser }) => {
  test.setTimeout(90_000);
  const activityName = newActivityName();
  await signUp(page);
  await page.getByRole('link', { name: '호스트 입점 신청' }).click();
  await expect(page).toHaveURL(APPLICATION);
  await apply(page, activityName);

  // 호스트가 아닌 회원이 로그인한 채 열면 권한 없음 (001 web-routes 1장)
  await page.goto('/host');
  await expect(page.getByRole('heading', { name: '볼 수 없는 화면이에요' })).toBeVisible();

  const admin = await openAdmin(browser);
  await openReview(admin, activityName);
  await button(admin, '반려').click();
  await admin.getByRole('dialog').getByLabel('반려 사유').fill('소개를 더 적어 주십시오.');
  await admin.getByRole('dialog').getByRole('button', { name: '반려', exact: true }).click();
  await expect(admin.getByText('입점 신청을 반려했습니다.')).toBeVisible();

  await page.goto(APPLICATION);
  await expect(page.getByText('사유: 소개를 더 적어 주십시오.')).toBeVisible();
  await expect(page.getByRole('textbox', { name: '활동명' })).toHaveValue(activityName);
  await page.getByText('사업자', { exact: true }).click();
  await page.getByRole('textbox', { name: '상호' }).fill('흙과손 공방');
  await page.getByRole('textbox', { name: '사업자등록번호' }).fill('123-45-67890');
  await button(page, '다시 신청하기').click();
  await expect(page.getByRole('heading', { name: '심사 중이에요' })).toBeVisible();

  await approve(admin, activityName);
  await page.reload();
  await page.getByRole('link', { name: '호스트 센터로 가기' }).click();
  await expect(page).toHaveURL('/host');
  await expect(page.getByRole('heading', { name: `안녕하세요, ${activityName} 님` })).toBeVisible();
  await page.goto('/me');
  await expect(page.getByRole('link', { name: '호스트 센터', exact: true })).toBeVisible();
  await admin.context().close();
});

test('호스트 센터 로그인은 호스트를 원래 화면으로, 호스트가 아닌 회원을 입점 신청으로 보낸다', async ({ page, browser }) => {
  test.setTimeout(90_000);
  const activityName = newActivityName();
  const email = await signUp(page);

  const visitor = await (await browser.newContext()).newPage();
  await visitor.goto('/host/profile');
  await expect(visitor).toHaveURL('/host/login?next=%2Fhost%2Fprofile');
  await logIn(visitor, email, PASSWORD);
  await expect(visitor).toHaveURL(APPLICATION);
  // 이미 로그인한 채 열어도 같다
  await visitor.goto('/host/login');
  await expect(visitor).toHaveURL(APPLICATION);
  await apply(visitor, activityName);

  const admin = await openAdmin(browser);
  await approve(admin, activityName);
  await visitor.goto('/host/login?next=%2Fhost%2Fprofile');
  await expect(visitor).toHaveURL('/host/profile');
  await visitor.context().clearCookies();
  await visitor.reload();
  await expect(visitor).toHaveURL('/host/login?next=%2Fhost%2Fprofile');
  await logIn(visitor, email, PASSWORD);
  await expect(visitor).toHaveURL('/host/profile');
  await expect(visitor.getByRole('heading', { name: '호스트 프로필' })).toBeVisible();
  await admin.context().close();
  await visitor.context().close();
});

test('정지하면 모든 화면에 안내가 보이고, 해제하면 프로필을 고치고 그만둔 뒤 다시 신청할 수 있다', async ({ page, browser }) => {
  test.setTimeout(120_000);
  const activityName = newActivityName();
  await signUp(page);
  await apply(page, activityName);
  const admin = await openAdmin(browser);
  await approve(admin, activityName);

  await admin.goto(`/admin/hosts?activityName=${encodeURIComponent(activityName)}`);
  await admin.getByRole('link', { name: activityName, exact: true }).click();
  await button(admin, '활동 정지').click();
  await admin.getByRole('dialog').getByLabel('정지 사유').fill('연락 두절 신고');
  await admin.getByRole('dialog').getByRole('button', { name: '활동 정지' }).click();
  await expect(admin.getByText('활동 정지 중입니다.')).toBeVisible();

  await page.goto(APPLICATION);
  await expect(page.getByRole('heading', { name: '활동이 정지됐어요' })).toBeVisible();
  for (const path of ['/host', '/host/profile']) {
    await page.goto(path);
    await expect(page.getByText('사유: 연락 두절 신고'), path).toBeVisible();
  }
  await expect(page.getByText('활동 정지 중에는 그만둘 수 없어요.')).toBeVisible();
  await expect(button(page, '호스트 그만두기')).toBeDisabled();

  await button(admin, '정지 해제').click();
  await expect(admin.getByText('활동 정지를 해제했습니다.')).toBeVisible();
  await page.reload();
  await expect(button(page, '호스트 그만두기')).toBeEnabled();
  await expect(page.getByText('사유: 연락 두절 신고')).toHaveCount(0);

  // 저장하지 않은 프로필이 있어도 활동명 요청이 그 입력을 지우지 않는다
  const intro = page.getByRole('textbox', { name: '소개' });
  await intro.fill('고친 소개예요.');
  await page.getByRole('textbox', { name: '새 활동명' }).fill(activityName);
  await button(page, '변경 요청').click();
  await expect(page.getByRole('textbox', { name: '새 활동명' })).toHaveAttribute('aria-invalid', 'true');
  await page.getByRole('textbox', { name: '새 활동명' }).fill(`${activityName} 새이름`);
  await button(page, '변경 요청').click();
  await expect(page.getByText('변경 심사 중')).toBeVisible();
  await expect(intro).toHaveValue('고친 소개예요.');
  await page.getByRole('link', { name: '첫 화면' }).click();
  await page.getByRole('dialog', { name: '이 화면에서 나갈까요?' }).getByRole('button', { name: '머무르기' }).click();
  const picture = await page.evaluate(() => {
    const canvas = document.createElement('canvas');
    canvas.width = 40;
    canvas.height = 40;
    canvas.getContext('2d')?.fillRect(0, 0, 40, 40);
    return canvas.toDataURL('image/png').split(',')[1];
  });
  await page
    .getByLabel('사진 추가')
    .setInputFiles({ name: '프로필.png', mimeType: 'image/png', buffer: Buffer.from(picture, 'base64') });
  await expect(page.getByRole('img', { name: '올린 사진' })).toBeVisible();
  await button(page, '저장').click();
  await expect(page.getByText('프로필을 저장했어요.')).toBeVisible();
  await page.reload();
  await expect(page.getByRole('img', { name: '올린 사진' })).toBeVisible();

  await button(page, '호스트 그만두기').click();
  await page.getByRole('dialog', { name: '호스트를 그만둘까요?' }).getByRole('button', { name: '호스트 그만두기' }).click();
  await expect(page).toHaveURL(APPLICATION);
  await expect(page.getByText('호스트를 그만뒀어요.')).toBeVisible();
  await expect(page.getByRole('textbox', { name: '활동명' })).toHaveValue(activityName);
  await expect(page.getByRole('textbox', { name: '소개' })).toHaveValue('고친 소개예요.');
  await button(page, '다시 신청하기').click();
  await expect(page.getByRole('heading', { name: '심사 중이에요' })).toBeVisible();
  await approve(admin, activityName);
  // 승인되면 보관한 프로필과 사진을 이어서 쓴다 (005 FR-008)
  await page.goto('/host/profile');
  await expect(page.getByRole('img', { name: '올린 사진' })).toBeVisible();
  await page.goto('/host');
  await expect(page.getByRole('heading', { name: `안녕하세요, ${activityName} 님` })).toBeVisible();
  await admin.context().close();
});
