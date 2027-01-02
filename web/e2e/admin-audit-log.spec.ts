import { randomUUID } from 'node:crypto';

import { expect, test } from '@playwright/test';

import { apply, approve, newActivityName, openAdmin } from './hosts';
import { button, signUp } from './members';
import { openAs } from './operators';
import { row } from './programs';

const REASON = '예약 손님 다수의 연락 두절 신고';

test('운영 담당의 정지와 회원 조회를 최고 관리자가 찾아 전후 값을 본다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const activityName = newActivityName();
  await signUp(page);
  await apply(page, activityName);
  const admin = await openAdmin(browser);
  await approve(admin, activityName);

  // 다시 시도할 때 이메일이 겹치지 않게 매번 다른 이름
  const operator = `정운영${randomUUID().slice(0, 6)}`;
  const operations = await openAs(browser, admin, operator, '운영 담당');
  await operations.goto(`/admin/hosts?activityName=${encodeURIComponent(activityName)}`);
  await operations.getByRole('link', { name: activityName }).click();
  await button(operations, '활동 정지').click();
  const dialog = operations.getByRole('dialog', { name: '활동 정지' });
  await dialog.getByLabel('정지 사유').fill(REASON);
  await dialog.getByRole('button', { name: '활동 정지' }).click();
  await expect(operations.getByText('호스트의 활동을 정지했습니다.')).toBeVisible();
  await operations.getByRole('link', { name: '김가치' }).click();
  await expect(operations.getByRole('heading', { name: '예약 이력' })).toBeVisible();
  await expect(operations.getByText('이 화면을 열 때마다 개인정보를 본 기록이 남습니다.')).toBeVisible();

  // 012 US1 시나리오 5
  await expect(operations.getByRole('button', { name: '시스템' })).toHaveCount(0);
  await operations.goto('/admin/audit-logs');
  await expect(operations.getByRole('heading', { name: '권한이 없는 메뉴입니다' })).toBeVisible();

  // 운영자 계정 화면에 있어 시스템 묶음은 이미 펼쳐져 있음
  await admin.getByRole('link', { name: '운영 기록' }).click();
  const searchOperator = async () => {
    const operators = admin.getByLabel('운영자', { exact: true });
    const value = await operators.locator('option', { hasText: operator }).getAttribute('value');
    await operators.selectOption(value);
    await button(admin, '검색').click();
  };
  await searchOperator();
  const suspended = row(admin, REASON).filter({ hasText: activityName });
  await expect(suspended).toContainText('호스트 활동 정지');
  await suspended.getByRole('button', { name: /자세히$/ }).click();
  await expect(admin.getByText('상태: 활동 중')).toBeVisible();
  await expect(admin.getByText('상태: 활동 정지')).toBeVisible();

  await button(admin, '접근 기록').click();
  await searchOperator();
  // 검색 결과가 오기 전에는 함께 도는 다른 테스트의 기록도 보이므로, 이 운영자의 기록만 남기를 기다림
  await expect(row(admin, '로그인 성공')).toHaveCount(1);
  await expect(row(admin, '로그인 성공')).toContainText(operator);
  await expect(row(admin, '회원 상세')).toContainText(activityName);

  await operations.context().close();
  await admin.context().close();
});

test.describe('월 점검', () => {
  // 한 달에 한 번만 표시할 수 있어 다시 시도하지 않음
  test.describe.configure({ retries: 0 });

  test('최고 관리자가 지난달의 점검 완료를 메모와 함께 표시한다', async ({ browser }) => {
    const admin = await openAdmin(browser);
    await admin.goto('/admin/audit-logs');
    const check = admin.getByRole('button', { name: /점검 완료 표시$/ });
    await check.click();
    const checking = admin.getByRole('dialog', { name: /점검 완료 표시$/ });
    await checking.getByLabel('메모').fill('이상 없음');
    await checking.getByRole('button', { name: '점검 완료 표시' }).click();
    await expect(admin.getByText(/기록을 점검 완료로 표시했습니다\.$/)).toBeVisible();
    await expect(check).toHaveCount(0);
    await admin.getByRole('button', { name: /점검 완료$/ }).click();
    await expect(admin.getByText(/박운영 · .+ · 이상 없음$/)).toBeVisible();
    await admin.context().close();
  });
});
