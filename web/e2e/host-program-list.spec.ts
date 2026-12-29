import { expect, test } from '@playwright/test';

import { mockApi, mockHostLogin, ok } from './mockApi';

const PROGRAMS = (['PUBLIC', 'DRAFT', 'OPERATOR_HIDDEN', 'PRIVATE'] as const).map((status, index) => ({
  id: index + 1,
  title: `도자기 클래스 ${index + 1} ${'흙으로 컵과 접시를 만드는 '.repeat(3)}`.trim(),
  coverImageUrl: null,
  type: 'SINGLE',
  status,
  categoryHidden: false,
  upcomingScheduleCount: 2,
  pendingBookingCount: 0,
  price: 30000,
  confirmMode: 'APPROVAL',
  updatedAt: '2026-12-01T10:00:00+09:00',
  version: 1,
}));

test('표가 본문보다 넓어도 관리 열이 남고, 더 보기 목록이 표에 잘리지 않는다', async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 850 });
  await mockHostLogin(page);
  await mockApi(
    page,
    '/api/host/programs',
    ok({ items: PROGRAMS, page: 1, size: 20, totalElements: 4, totalPages: 1 }),
  );
  await mockApi(page, '/api/price-ranges', ok({ items: [] }));
  await page.goto('/host/programs');
  const last = page.getByRole('row').filter({ hasText: '도자기 클래스 4' });
  await expect(last).toBeVisible();
  const scrollable = await page.getByRole('table').evaluate((table) => table.scrollWidth - table.parentElement!.clientWidth);
  expect(scrollable).toBeGreaterThan(0);

  const more = last.getByRole('button', { name: /^도자기 클래스 4 .*더 보기$/ });
  await expect(more).toBeInViewport({ ratio: 1 });
  await more.click();
  await expect(last.getByRole('button', { name: '복제' })).toBeInViewport({ ratio: 1 });
  const remove = last.getByRole('button', { name: '삭제', exact: true });
  await expect(remove).toBeInViewport({ ratio: 1 });
  await remove.click();
  await expect(page.getByRole('dialog', { name: '프로그램을 삭제할까요?' })).toBeVisible();
  await expect(remove).toBeHidden();
  await page.getByRole('dialog').getByRole('button', { name: '닫기' }).click();

  // 스위치를 눌러도 상세로 옮기지 않음
  await page.getByRole('switch', { name: /^도자기 클래스 1 .*공개$/ }).click();
  await expect(page.getByRole('dialog', { name: '프로그램을 비공개로 바꿀까요?' })).toBeVisible();
  await expect(page).toHaveURL('/host/programs');
});
