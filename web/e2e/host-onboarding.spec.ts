import { expect, test } from '@playwright/test';

import { apply, APPLICATION, approve, newActivityName, openAdmin, openReview } from './hosts';
import { button, logIn, PASSWORD, pngFile, signUp } from './members';

test('신청, 반려, 다시 신청, 승인을 거쳐 다시 로그인하지 않고 호스트 센터에 들어간다', async ({ page, browser }) => {
  test.setTimeout(90_000);
  const activityName = newActivityName();
  await signUp(page);
  await page.getByRole('main').getByRole('link', { name: '호스트 입점 신청' }).click();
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
  await expect(page.getByRole('main').getByRole('link', { name: '호스트 센터', exact: true })).toBeVisible();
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
  await expect(page.getByRole('complementary', { name: '손님에게 보이는 모습' })).toContainText('고친 소개예요.');
  await button(page, '활동명 변경 요청').click();
  await page.getByRole('textbox', { name: '새 활동명' }).fill(activityName);
  await button(page, '변경 요청').click();
  await expect(page.getByRole('textbox', { name: '새 활동명' })).toHaveAttribute('aria-invalid', 'true');
  await page.getByRole('textbox', { name: '새 활동명' }).fill(`${activityName} 새이름`);
  await button(page, '변경 요청').click();
  await expect(page.getByText('변경 심사 중')).toBeVisible();
  await expect(intro).toHaveValue('고친 소개예요.');
  await page.getByRole('link', { name: '첫 화면' }).click();
  await page.getByRole('dialog', { name: '이 화면에서 나갈까요?' }).getByRole('button', { name: '머무르기' }).click();
  await page.getByRole('group', { name: '프로필 사진' }).getByLabel('사진 추가').setInputFiles(await pngFile(page, '프로필.png'));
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
