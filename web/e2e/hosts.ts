import { randomUUID } from 'node:crypto';

import { expect, type Browser, type Page } from '@playwright/test';

import { button } from './members';
import { ADMIN_LOGIN } from './realServer';

export const APPLICATION = '/me/host-application';

/** 다른 테스트와 겹치지 않는 활동명 */
export const newActivityName = () => `공방 ${randomUUID().slice(0, 8)}`;

/** 처음 로그인을 마친 최고 관리자의 화면 */
export const openAdmin = async (browser: Browser) => (await browser.newContext({ storageState: ADMIN_LOGIN })).newPage();

/** 입점 신청 양식을 채워 신청한다 */
export async function apply(page: Page, activityName: string) {
  await page.goto(APPLICATION);
  await page.getByRole('textbox', { name: '활동명' }).fill(activityName);
  await page.getByRole('textbox', { name: '소개' }).fill('도자기 공방이에요.');
  await page.getByRole('textbox', { name: '연락처' }).fill('02-123-4567');
  await button(page, '신청하기').click();
  await expect(page.getByRole('heading', { name: '심사 중이에요' })).toBeVisible();
}

/** 심사 목록에서 그 활동명의 신청을 연다 */
export async function openReview(admin: Page, activityName: string) {
  await admin.goto(`/admin/host-reviews?activityName=${encodeURIComponent(activityName)}`);
  await admin.getByRole('link', { name: activityName, exact: true }).click();
  await expect(admin.getByRole('heading', { name: '입점 신청 상세' })).toBeVisible();
}

export async function approve(admin: Page, activityName: string) {
  await openReview(admin, activityName);
  await button(admin, '승인').click();
  await expect(admin.getByText('입점 신청을 승인했습니다.')).toBeVisible();
}
