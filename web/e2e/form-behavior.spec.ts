import { expect, test, type Page } from '@playwright/test';

import { fail, mockApi, mockOperatorLogin, ok } from './mockApi';

const FORM = '/admin/e2e/form';
const API = '/api/admin/e2e/form';
const title = (page: Page) => page.getByRole('textbox', { name: '제목' });
const leaveDialog = (page: Page) => page.getByRole('dialog', { name: '이 화면에서 나가시겠습니까' });

async function openForm(page: Page) {
  await page.goto('/admin');
  await page.goto('/admin/e2e/data');
  await page.goto(FORM);
  await expect(title(page)).toHaveValue('처음 제목');
}

test.beforeEach(async ({ page }) => {
  await mockOperatorLogin(page);
  await mockApi(page, '/api/admin/e2e/data', ok('데이터 화면'));
});

test.describe('이탈 경고', () => {
  test.beforeEach(async ({ page }) => {
    await mockApi(page, API, ok({ title: '처음 제목', memo: '', version: 0 }));
    await openForm(page);
  });

  test('고친 것이 없으면 바로 나간다', async ({ page }) => {
    await page.getByRole('link', { name: '대시보드' }).click();
    await expect(page).toHaveURL('/admin');
  });

  test('메뉴를 누르면 묻고, 머무르면 입력이 남고, 나가면 옮긴다', async ({ page }) => {
    await title(page).fill('고친 제목');
    await page.getByRole('link', { name: '대시보드' }).click();
    await leaveDialog(page).getByRole('button', { name: '머무르기' }).click();
    await expect(page).toHaveURL(FORM);
    await expect(title(page)).toHaveValue('고친 제목');

    await page.getByRole('link', { name: '대시보드' }).click();
    await leaveDialog(page).getByRole('button', { name: '나가기' }).click();
    await expect(page).toHaveURL('/admin');
  });

  test('뒤로 가기도 묻고, 머문 뒤 다시 눌러도 묻는다', async ({ page }) => {
    await title(page).fill('고친 제목');
    await page.goBack();
    await leaveDialog(page).getByRole('button', { name: '머무르기' }).click();
    await expect(title(page)).toHaveValue('고친 제목');

    await page.goBack();
    await leaveDialog(page).getByRole('button', { name: '나가기' }).click();
    await expect(page).toHaveURL('/admin/e2e/data');
  });

  test('새로고침하면 브라우저가 묻는다', async ({ page }) => {
    await title(page).fill('고친 제목');
    const asked = page.waitForEvent('dialog');
    void page.reload().catch(() => undefined);
    const dialog = await asked;
    expect(dialog.type()).toBe('beforeunload');
    await dialog.dismiss();
    await expect(title(page)).toHaveValue('고친 제목');
  });
});

test.describe('앱이나 공유 링크로 바로 열려 이전 화면이 없을 때', () => {
  const APPLICATION = '/api/me/host-application';
  const NONE = { state: 'NONE', content: null, requestedAt: null, rejectReason: null };
  const back = (page: Page) => page.getByRole('button', { name: '뒤로 가기' });

  /** 방문 기록이 없는 새 창에서 입점 신청을 열어 채운다 */
  async function openDirectly(opener: Page) {
    const context = opener.context();
    await mockApi(context, '/api/me', ok({ id: 1, email: 'gachi@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 }));
    await opener.goto('/login');
    const opened = context.waitForEvent('page');
    await opener.evaluate(() => void window.open('/me/host-application', '_blank', 'noopener'));
    const page = await opened;
    await page.setViewportSize({ width: 390, height: 844 });
    await page.getByRole('textbox', { name: '활동명' }).fill('흙과손');
    await page.getByRole('textbox', { name: '소개' }).fill('도자기 공방이에요.');
    await page.getByRole('textbox', { name: '연락처' }).fill('02-123-4567');
    return page;
  }

  test('저장한 뒤 뒤로 가면 첫 화면으로 간다', async ({ page: opener }) => {
    const pending = { ...NONE, state: 'PENDING', requestedAt: '2026-12-20T01:12:00Z' };
    await mockApi(opener.context(), APPLICATION, ok(NONE), ok(pending));
    const page = await openDirectly(opener);
    await page.getByRole('button', { name: '신청하기' }).click();
    await expect(page.getByRole('heading', { name: '심사 중이에요' })).toBeVisible();
    await back(page).click();
    await expect(page).toHaveURL('/');
  });

  test('저장하지 않았으면 묻고, 나가면 첫 화면으로 간다', async ({ page: opener }) => {
    await mockApi(opener.context(), APPLICATION, ok(NONE));
    const page = await openDirectly(opener);
    await back(page).click();
    const dialog = page.getByRole('dialog', { name: '이 화면에서 나갈까요?' });
    await dialog.getByRole('button', { name: '머무르기' }).click();
    await expect(page.getByRole('textbox', { name: '활동명' })).toHaveValue('흙과손');
    await back(page).click();
    await dialog.getByRole('button', { name: '나가기' }).click();
    await expect(page).toHaveURL('/');
  });
});

test('칸을 벗어나면 오류를 보이고, 제출하면 첫 오류 칸으로 간다', async ({ page }) => {
  await mockApi(page, API, ok({ title: '처음 제목', memo: '', version: 0 }));
  await openForm(page);

  await title(page).fill('');
  await expect(page.getByText('제목을 입력하십시오.')).toBeHidden();
  await title(page).blur();
  await expect(page.getByText('제목을 입력하십시오.')).toBeVisible();

  await page.getByRole('button', { name: '저장' }).click();
  await expect(title(page)).toBeFocused();
  await expect(page.getByText('메모를 입력하십시오.')).toBeVisible();
});

test('서버가 거절한 오류를 칸 아래와 양식 위에 보이고 입력은 남긴다', async ({ page }) => {
  await mockApi(
    page,
    API,
    ok({ title: '처음 제목', memo: '', version: 0 }),
    fail(400, 'VALIDATION_FAILED', {
      fieldErrors: [
        { field: 'memo', message: '메모가 너무 깁니다.' },
        { field: 'period', message: '기간이 겹칩니다.' },
      ],
    }),
  );
  await openForm(page);
  await page.getByRole('textbox', { name: '메모' }).fill('긴 메모');
  await page.getByRole('button', { name: '저장' }).click();

  await expect(page.getByRole('textbox', { name: '메모' })).toHaveAccessibleDescription(/메모가 너무 깁니다/);
  await expect(page.getByRole('textbox', { name: '메모' })).toBeFocused();
  await expect(page.getByRole('alert').filter({ hasText: '기간이 겹칩니다.' })).toBeVisible();
  await expect(page.getByRole('textbox', { name: '메모' })).toHaveValue('긴 메모');
});

test('다른 사용자가 먼저 고쳤으면 안내하고, 다시 불러오기 전까지 입력을 남긴다', async ({ page }) => {
  await mockApi(
    page,
    API,
    ok({ title: '처음 제목', memo: '', version: 0 }),
    fail(409, 'CONFLICT_MODIFIED'),
    ok({ title: '남이 고친 제목', memo: '남의 메모', version: 1 }),
  );
  await openForm(page);
  await title(page).fill('내 제목');
  await page.getByRole('textbox', { name: '메모' }).fill('내 메모');
  await page.getByRole('button', { name: '저장' }).click();

  await expect(page.getByText('다른 사용자가 먼저 수정했습니다.')).toBeVisible();
  await expect(title(page)).toHaveValue('내 제목');
  await page.getByRole('button', { name: '최신 내용 불러오기' }).click();
  await expect(title(page)).toHaveValue('남이 고친 제목');
  await expect(page.getByText('다른 사용자가 먼저 수정했습니다.')).toBeHidden();
});

test('저장하면 짧게 알리고, 그 뒤에는 경고 없이 나간다', async ({ page }) => {
  const saved = { title: '새 제목', memo: '메모', version: 1 };
  await mockApi(page, API, ok({ title: '처음 제목', memo: '', version: 0 }), ok(saved));
  await openForm(page);
  await title(page).fill('새 제목');
  await page.getByRole('textbox', { name: '메모' }).fill('메모');
  await page.getByRole('button', { name: '저장' }).click();

  await expect(page.getByRole('status').getByText('저장했습니다.')).toBeVisible();
  await expect(page.getByRole('status').getByText('저장했습니다.')).toBeHidden({ timeout: 5000 });
  await page.getByRole('link', { name: '대시보드' }).click();
  await expect(page).toHaveURL('/admin');
});

test('저장에 실패하면 닫을 때까지 안내가 남고 입력도 남는다', async ({ page }) => {
  await mockApi(page, API, ok({ title: '처음 제목', memo: '메모', version: 0 }), fail(500, 'TEMPORARY_ERROR'));
  await openForm(page);
  await title(page).fill('새 제목');
  await page.getByRole('button', { name: '저장' }).click();

  const alert = page.getByRole('alert').filter({ hasText: '서버가 준 안내예요.' });
  await page.waitForTimeout(3500);
  await expect(alert).toBeVisible();
  await alert.getByRole('button', { name: '닫기' }).click();
  await expect(alert).toBeHidden();
  await expect(title(page)).toHaveValue('새 제목');
});

test.describe('쓰는 동안 로그인이 끝남', () => {
  const expired = fail(401, 'UNAUTHENTICATED');
  const expiredDialog = (page: Page) => page.getByRole('dialog', { name: '로그인이 끝났습니다' });

  test('저장할 때 알게 되면 입력을 남기고 안내하며, 새 탭에서 로그인한 뒤 저장할 수 있다', async ({ page }) => {
    const saved = { title: '새 제목', memo: '메모', version: 1 };
    await mockApi(page, API, ok({ title: '처음 제목', memo: '메모', version: 0 }), expired, ok(saved));
    await mockApi(page, '/api/admin/auth/refresh', expired);
    await openForm(page);
    await title(page).fill('새 제목');
    await page.getByRole('button', { name: '저장' }).click();

    const newTab = page.waitForEvent('popup');
    await expiredDialog(page).getByRole('link', { name: '새 탭에서 로그인' }).click();
    await expect(await newTab).toHaveURL(/\/admin(\/login)?$/);
    await expect(expiredDialog(page)).toBeHidden();
    await expect(page).toHaveURL(FORM);
    await expect(title(page)).toHaveValue('새 제목');

    await page.getByRole('button', { name: '저장' }).click();
    await expect(page.getByRole('status').getByText('저장했습니다.')).toBeVisible();
  });

  for (const edited of [true, false]) {
    test(`오래 두었을 때 고친 것이 ${edited ? '있으면 남아서 안내한다' : '없으면 로그인 화면으로 보낸다'}`, async ({ page }) => {
      await page.clock.install();
      await mockApi(page, API, ok({ title: '처음 제목', memo: '', version: 0 }));
      await openForm(page);
      if (edited) {
        await title(page).fill('쓰던 제목');
      }
      await mockApi(page, '/api/admin/auth/session', expired);
      await page.clock.runFor(31 * 60_000);

      if (edited) {
        await expect(expiredDialog(page)).toBeVisible();
        await expect(title(page)).toHaveValue('쓰던 제목');
        await expect(page).toHaveURL(FORM);
      } else {
        await expect(page).toHaveURL(/\/admin\/login\?next=/);
      }
    });
  }
});
