import { expect, test } from '@playwright/test';

import { fail, mockApi, mockHostLogin, mockOperatorLogin, ok } from './mockApi';

test.describe('손님 목록', () => {
  test.beforeEach(async ({ page }) => {
    await page.route('**/api/e2e/items*', (route) => {
      const from = Number(new URL(route.request().url()).searchParams.get('cursor') ?? 0);
      const items = Array.from({ length: Math.min(10, 25 - from) }, (_, i) => `항목 ${from + i + 1}`);
      const next = from + 10 < 25 ? String(from + 10) : null;
      return route.fulfill(ok({ items, nextCursor: next, totalElements: from === 0 ? 25 : null }));
    });
  });

  test('더보기를 누르면 이어 불러오고, 상세에서 돌아오면 보던 자리다', async ({ page }) => {
    await page.goto('/e2e/list');
    await expect(page.getByText('25개', { exact: true })).toBeVisible();
    await expect(page.getByRole('listitem')).toHaveCount(10);

    await expect(page.getByText('25개 중 10개를 봤어요')).toBeVisible();
    await page.getByRole('button', { name: '더보기' }).click();
    await expect(page.getByRole('listitem')).toHaveCount(20);
    await page.getByText('항목 15', { exact: true }).scrollIntoViewIfNeeded();
    const before = await page.evaluate(() => window.scrollY);
    expect(before).toBeGreaterThan(0);
    await page.getByText('항목 15', { exact: true }).click();
    await expect(page).toHaveURL(/\/e2e\/theme/);

    await page.goBack();
    await expect(page.getByText('항목 15', { exact: true })).toBeInViewport();
    expect(Math.abs((await page.evaluate(() => window.scrollY)) - before)).toBeLessThan(50);
  });
});

test('빈 목록은 이유와 다음에 할 일을 안내한다', async ({ page }) => {
  await mockApi(page, '/api/e2e/items', ok({ items: [], nextCursor: null, totalElements: 0 }));
  await page.goto('/e2e/list');
  await expect(page.getByText('조건에 맞는 항목이 없어요.')).toBeVisible();
  await expect(page.getByRole('button', { name: '조건 바꾸기' })).toBeVisible();
});

test.describe('관리 목록', () => {
  test.beforeEach(async ({ page }) => {
    await mockOperatorLogin(page);
    await page.route('**/api/admin/e2e/items*', (route) => {
      const query = new URL(route.request().url()).searchParams;
      const size = Number(query.get('size') ?? 10);
      const number = Number(query.get('page') ?? 1);
      return route.fulfill(
        ok({
          items: [{ id: number, title: `${query.get('keyword') ?? '전체'} ${query.get('sort')} ${number}쪽` }],
          page: number,
          size,
          totalElements: 45,
          totalPages: Math.ceil(45 / size),
        }),
      );
    });
  });

  test('조건, 정렬, 페이지가 주소에 담겨 새로고침해도 같다', async ({ page }) => {
    await page.goto('/admin/e2e/list');
    await page.getByRole('button', { name: '3쪽' }).click();
    await expect(page.getByText('전체 createdAt,desc 3쪽')).toBeVisible();

    // 검색 조건은 버튼을 눌러야 적용되고, 바뀌면 첫 페이지부터 보인다
    await page.getByRole('textbox', { name: '검색어' }).fill('도자기');
    await expect(page.getByText('전체 createdAt,desc 3쪽')).toBeVisible();
    await page.getByRole('button', { name: '검색', exact: true }).click();
    await expect(page.getByText('도자기 createdAt,desc 1쪽')).toBeVisible();

    await page.getByRole('combobox', { name: '정렬' }).selectOption({ label: '제목순' });
    await page.getByRole('combobox', { name: '한 번에 보기' }).selectOption('20');
    await expect(page.getByText('도자기 title,asc 1쪽')).toBeVisible();
    await expect(page.getByText('45건 · 제목순')).toBeVisible();
    await page.getByRole('button', { name: '2쪽' }).click();
    await page.reload();
    await expect(page.getByText('도자기 title,asc 2쪽')).toBeVisible();
    await expect(page.getByRole('button', { name: '3쪽' })).toBeVisible();
    await expect(page.getByRole('button', { name: '4쪽' })).toBeHidden();

    await page.getByRole('button', { name: '검색어: 도자기 해제' }).click();
    await expect(page.getByText('전체 title,asc 1쪽')).toBeVisible();
    await expect(page.getByRole('textbox', { name: '검색어' })).toHaveValue('');
  });
});

test('표의 긴 글은 줄이고 초점을 두면 전체를 보이며, 넓은 표는 표만 가로로 스크롤한다', async ({ page }) => {
  await mockOperatorLogin(page);
  const title = '아주 긴 프로그램 제목 '.repeat(8).trim();
  const row = { id: 1, title, memo: title, name: title, reason: title };
  await mockApi(page, '/api/admin/e2e/items', ok({ items: [row], page: 1, size: 10, totalElements: 1, totalPages: 1 }));
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto('/admin/e2e/list');

  const cell = page.getByRole('link', { name: title });
  expect((await cell.boundingBox())?.width).toBe(240);
  await expect(page.getByTestId('full-text')).toHaveCount(0);
  await cell.focus();
  await expect(page.getByTestId('full-text')).toHaveText(title);
  await cell.blur();

  // 링크가 아닌 칸도 키보드로 전체 글을 볼 수 있어야 한다
  await page.getByRole('cell', { name: title }).nth(1).locator('[tabindex="0"]').focus();
  await expect(page.getByTestId('full-text')).toHaveText(title);

  const pageOverflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(pageOverflow).toBeLessThanOrEqual(0);
  const tableOverflow = await page.getByRole('table').evaluate((table) => {
    const box = table.parentElement as HTMLElement;
    return box.scrollWidth - box.clientWidth;
  });
  expect(tableOverflow).toBeGreaterThan(0);
});

test('여러 장 중 조건을 어긴 사진만 이유와 함께 거절한다', async ({ page }) => {
  await mockHostLogin(page);
  await page.goto('/host/e2e/images');
  const photo = await page.evaluate(async () => {
    const canvas = document.createElement('canvas');
    canvas.width = 40;
    canvas.height = 20;
    canvas.getContext('2d')?.fillRect(0, 0, 40, 20);
    return canvas.toDataURL('image/png').split(',')[1];
  });
  const png = Buffer.from(photo, 'base64');
  let sent = 0;
  await page.route('**/api/host/images', (route) => {
    expect(route.request().headers()['content-type']).toContain('multipart/form-data');
    sent += 1;
    if (sent === 2) {
      return route.fulfill(fail(400, 'IMAGE_INVALID_TYPE'));
    }
    return route.fulfill({ ...ok({ imageId: sent, url: `data:image/png;base64,${photo}`, width: 40, height: 20 }), status: 201 });
  });

  await page.getByLabel('사진 추가').setInputFiles([
    { name: '정상1.png', mimeType: 'image/png', buffer: png },
    { name: '움직임.gif', mimeType: 'image/gif', buffer: png },
    { name: '서버거절.png', mimeType: 'image/png', buffer: png },
    { name: '큰사진.jpg', mimeType: 'image/jpeg', buffer: Buffer.alloc(10 * 1024 * 1024 + 1) },
    { name: '깨짐.jpg', mimeType: 'image/jpeg', buffer: Buffer.from('사진 아님') },
    { name: '정상2.png', mimeType: 'image/png', buffer: png },
  ]);

  await expect(page.getByRole('img', { name: '올린 사진' })).toHaveCount(2);
  expect(sent).toBe(3);
  const rejected = page.getByRole('alert').filter({ hasText: '올리지 못한 사진' });
  await expect(rejected).toContainText('움직임.gif: JPG, PNG, WEBP 사진만 올릴 수 있어요.');
  await expect(rejected).toContainText('서버거절.png: JPG, PNG, WEBP 사진만 올릴 수 있어요.');
  await expect(rejected).toContainText('큰사진.jpg: 사진은 한 장에 10MB까지 올릴 수 있어요.');
  await expect(rejected).toContainText('깨짐.jpg');
  await expect(rejected).not.toContainText('정상');
});
