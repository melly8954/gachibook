import { expect, test, type Page } from '@playwright/test';

import { mockApi, mockOperatorLogin, ok } from './mockApi';

const HOSTS = Array.from({ length: 50 }, (_, index) => ({
  memberId: index + 1,
  activityName: `공방 ${index + 1}`,
  memberName: '김호스트',
  maskedPhone: '010-****-5678',
  status: 'ACTIVE',
  publicProgramCount: 0,
  approvedAt: '2026-12-01T10:00:00+09:00',
}));
const OPERATOR = {
  id: 7,
  name: '이운영',
  email: 'lee@gachibook.example',
  roles: ['OPERATOR'],
  active: true,
  otpEnrolled: true,
  self: false,
  tempPasswordExpiresAt: null,
  lastLoginAt: null,
  createdAt: '2026-12-01T10:00:00+09:00',
  version: 1,
};

async function openHosts(page: Page) {
  await mockOperatorLogin(page);
  await mockApi(page, '/api/admin/hosts', ok({ items: HOSTS, page: 1, size: 50, totalElements: 50, totalPages: 1 }));
  await mockApi(
    page,
    '/api/admin/hosts/40',
    ok({
      ...HOSTS[39],
      type: 'INDIVIDUAL',
      intro: '흙으로 만들어요.',
      phone: '010-****-5678',
      profileImage: null,
      suspensions: [],
      nameHistory: [],
    }),
  );
  await mockApi(
    page,
    '/api/admin/hosts/40/programs',
    ok({ items: [], page: 1, size: 10, totalElements: 0, totalPages: 0 }),
  );
  await page.goto('/admin/hosts?size=50&status=ACTIVE');
}

test('행을 눌러 상세로 가고, 제목 위 링크로 보던 조건과 자리에 돌아온다', async ({ page }) => {
  await openHosts(page);
  const row = page.getByRole('row', { name: '공방 40 ' });
  await row.scrollIntoViewIfNeeded();
  const before = await page.evaluate(() => window.scrollY);
  expect(before).toBeGreaterThan(300);
  // 활동명이 아닌 칸
  await row.getByRole('cell', { name: '김호스트' }).click();
  await expect(page).toHaveURL(/\/admin\/hosts\/40$/);
  await expect(page.getByRole('heading', { name: '공방 40', level: 1 })).toBeVisible();

  await page.getByRole('main').getByRole('link', { name: '호스트', exact: true }).click();
  await expect(page).toHaveURL(/\/admin\/hosts\?size=50&status=ACTIVE$|\/admin\/hosts\?status=ACTIVE&size=50$/);
  await expect.poll(() => page.evaluate(() => window.scrollY)).toBe(before);

  // 메뉴로 새로 열면 맨 위부터
  await page.getByRole('link', { name: '호스트', exact: true }).click();
  await expect(page).toHaveURL(/\/admin\/hosts$/);
});

test('저장 버튼은 화면 오른쪽 아래에 고정되고, 고친 내용이 있으면 제목 위 링크도 묻는다', async ({ page }) => {
  await mockOperatorLogin(page);
  await mockApi(page, '/api/admin/operators/7', ok(OPERATOR));
  await mockApi(page, '/api/admin/operators', ok({ items: [], page: 1, size: 10, totalElements: 0, totalPages: 0 }));
  for (const height of [500, 1000]) {
    await page.setViewportSize({ width: 1280, height });
    await page.goto('/admin/operators/7');
    const box = (await page.getByRole('button', { name: '저장' }).boundingBox())!;
    expect(height - (box.y + box.height)).toBeLessThan(20);
    expect(1280 - (box.x + box.width)).toBeLessThan(60);
  }

  await page.getByLabel('이름').fill('이운용');
  await page.getByRole('main').getByRole('link', { name: '운영자 계정' }).click();
  await expect(page.getByRole('dialog', { name: '이 화면에서 나가시겠습니까' })).toBeVisible();
  await expect(page).toHaveURL(/\/admin\/operators\/7$/);
});
