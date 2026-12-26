import { expect, test, type Page } from '@playwright/test';

import { fail, mockApi, mockOperatorLogin, ok } from './mockApi';

const CATEGORIES = '/admin/categories';
const API = '/api/admin/categories';
const RANGES = '/admin/price-ranges';
const RANGES_API = '/api/admin/price-ranges';

type Category = { id: number; name: string; icon: string; hidden: boolean; programCount: number; publicProgramCount: number; version: number };
type Item = { id: number; version: number };

const category = (id: number, name: string, extra: Partial<Category> = {}): Category => ({
  id,
  name,
  icon: 'AMPHORA',
  hidden: false,
  programCount: 0,
  publicProgramCount: 0,
  version: 0,
  ...extra,
});
const THREE = [category(1, '공예'), category(2, '요리'), category(3, '원예')];

const row = (page: Page, name: string) => page.getByRole('row').filter({ hasText: name });
const handle = (page: Page, name: string) => page.getByRole('button', { name: `${name} 순서 바꾸기` });
const nameInput = (page: Page) => page.getByRole('textbox', { name: '이름' });
const names = (page: Page) => page.getByTestId('row-name');
const conflictNotice = (page: Page) => page.getByText('다른 사용자가 먼저 수정했습니다.');
const leaveDialog = (page: Page) => page.getByRole('dialog', { name: '이 화면에서 나가시겠습니까' });

/** 순서 바꾸기 요청의 본문을 모으고, 보낸 순서대로 version을 올려 답한다 */
async function mockOrder(page: Page, items: Category[]) {
  const sent: Item[][] = [];
  await page.route(
    (url) => url.pathname === `${API}/order`,
    (route) => {
      const order = (route.request().postDataJSON() as { items: Item[] }).items;
      sent.push(order);
      const next = order.map(({ id, version }) => ({ ...items.find((item) => item.id === id), version: version + 1 }));
      return route.fulfill(ok({ items: next }));
    },
  );
  return sent;
}

test.beforeEach(({ page }) => mockOperatorLogin(page));

test.describe('카테고리 관리', () => {
  test('항목이 많아도 페이지 번호 없이 모두 보인다', async ({ page }) => {
    await mockApi(page, API, ok({ items: Array.from({ length: 11 }, (_, i) => category(i + 1, `분류 ${i + 1}`)) }));
    await page.goto(CATEGORIES);
    await expect(names(page)).toHaveCount(11);
    await expect(page.getByRole('navigation', { name: /페이지/ })).toHaveCount(0);
  });

  test('목록 안에서 이름을 고쳐 저장한다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    let body: unknown;
    await page.route(
      (url) => url.pathname === `${API}/2`,
      (route) => {
        body = route.request().postDataJSON();
        return route.fulfill(ok(category(2, '베이킹', { icon: 'CROISSANT', version: 1 })));
      },
    );
    await page.goto(CATEGORIES);
    await row(page, '요리').getByRole('button', { name: '수정' }).click();
    await expect(nameInput(page)).toBeFocused();
    await nameInput(page).fill(' 베이킹 ');
    await page.getByRole('radio', { name: '크루아상' }).check({ force: true });
    await page.getByRole('button', { name: '저장' }).click();

    await expect(page.getByRole('status').getByText('카테고리를 저장했습니다.')).toBeVisible();
    await expect(names(page)).toHaveText(['공예', '베이킹', '원예']);
    expect(body).toEqual({ name: '베이킹', icon: 'CROISSANT', hidden: false, version: 0 });
  });

  test('이름이 겹치면 이름 칸 아래에 보이고 입력이 남는다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    await mockApi(page, `${API}/2`, fail(422, 'CATEGORY_NAME_DUPLICATED', { message: '같은 이름의 카테고리가 있습니다.' }));
    await page.goto(CATEGORIES);
    await row(page, '요리').getByRole('button', { name: '수정' }).click();
    await nameInput(page).fill('공예');
    await page.getByRole('button', { name: '저장' }).click();

    await expect(nameInput(page)).toHaveAccessibleDescription(/같은 이름의 카테고리가 있습니다/);
    await expect(nameInput(page)).toHaveValue('공예');
  });

  test('다른 사용자가 먼저 고쳤으면 안내하고, 다시 불러오기 전까지 입력을 남긴다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }), ok({ items: [THREE[0], category(2, '제과', { version: 5 }), THREE[2]] }));
    await mockApi(page, `${API}/2`, fail(409, 'CONFLICT_MODIFIED'));
    await page.goto(CATEGORIES);
    await row(page, '요리').getByRole('button', { name: '수정' }).click();
    await nameInput(page).fill('베이킹');
    await page.getByRole('button', { name: '저장' }).click();

    await expect(conflictNotice(page)).toBeVisible();
    await expect(nameInput(page)).toHaveValue('베이킹');
    await page.getByRole('button', { name: '최신 내용 불러오기' }).click();
    await expect(nameInput(page)).toHaveValue('제과');
    await expect(conflictNotice(page)).toBeHidden();

    // 다시 저장하면 새로 받은 version을 보냄
    const saved = page.waitForRequest((request) => request.method() === 'PUT');
    await page.getByRole('button', { name: '저장' }).click();
    expect((await saved).postDataJSON()).toMatchObject({ version: 5 });
  });

  test('고치던 항목이 지워졌으면 알리고 목록으로 돌아온다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }), ok({ items: [THREE[0], THREE[2]] }));
    await mockApi(page, `${API}/2`, fail(409, 'CONFLICT_MODIFIED'));
    await page.goto(CATEGORIES);
    await row(page, '요리').getByRole('button', { name: '수정' }).click();
    await nameInput(page).fill('베이킹');
    await page.getByRole('button', { name: '저장' }).click();
    await page.getByRole('button', { name: '최신 내용 불러오기' }).click();

    await expect(page.getByRole('alert').getByText('고치던 카테고리가 삭제되었습니다.')).toBeVisible();
    await expect(names(page)).toHaveText(['공예', '원예']);
    await expect(handle(page, '공예')).toBeEnabled();
  });

  test('추가한 카테고리는 맨 뒤에 붙고, 아이콘을 골라야 한다', async ({ page }) => {
    await page.route(
      (url) => url.pathname === API,
      (route) =>
        route.fulfill(
          route.request().method() === 'POST' ? ok(category(4, '음악', { icon: 'MUSIC' })) : ok({ items: THREE }),
        ),
    );
    await page.goto(CATEGORIES);
    await page.getByRole('button', { name: '카테고리 추가' }).click();
    await nameInput(page).fill('음악');
    await page.getByRole('button', { name: '저장' }).click();
    await expect(page.getByText('아이콘을 고르십시오.')).toBeVisible();

    await page.getByRole('radio', { name: '음표' }).check({ force: true });
    await page.getByRole('button', { name: '저장' }).click();
    await expect(names(page)).toHaveText(['공예', '요리', '원예', '음악']);
  });

  test('숨김을 바로 바꾸고, 확인 창 없이 삭제한다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    const sent: string[] = [];
    await page.route(
      (url) => url.pathname === `${API}/3`,
      (route) => {
        const request = route.request();
        sent.push(`${request.method()} ${new URL(request.url()).search}${request.postData() ?? ''}`);
        return route.fulfill(request.method() === 'DELETE' ? ok(null) : ok(category(3, '원예', { hidden: true, version: 1 })));
      },
    );
    await page.goto(CATEGORIES);
    const hidden = page.getByRole('switch', { name: '원예 숨김' });
    await expect(hidden).not.toBeChecked();
    await hidden.click();
    await expect(hidden).toBeChecked();

    await row(page, '원예').getByRole('button', { name: '삭제' }).click();
    await expect(names(page)).toHaveText(['공예', '요리']);
    expect(sent).toEqual(['PUT {"name":"원예","icon":"AMPHORA","hidden":true,"version":0}', 'DELETE ?version=1']);
  });

  test('쓰는 프로그램이 있으면 숨길 때 영향을 보이고 삭제는 막는다', async ({ page }) => {
    const used = category(2, '요리', { programCount: 5, publicProgramCount: 2 });
    await mockApi(page, API, ok({ items: [THREE[0], used, THREE[2]] }));
    await mockApi(page, `${API}/2`, ok({ ...used, hidden: true, version: 1 }));
    await page.goto(CATEGORIES);
    await expect(row(page, '요리').getByRole('button', { name: '삭제' })).toBeDisabled();
    await expect(row(page, '공예').getByRole('button', { name: '삭제' })).toBeEnabled();
    await page.getByRole('switch', { name: '요리 숨김' }).click();
    await expect(row(page, '요리')).toContainText('공개 프로그램 2개가 손님에게 안 보이게 됩니다.');
  });

  test('비어 있으면 이유와 추가 버튼을 보인다', async ({ page }) => {
    await mockApi(page, API, ok({ items: [] }));
    await page.goto(CATEGORIES);
    await expect(page.getByText('등록한 카테고리가 없습니다.')).toBeVisible();
    await page.getByRole('button', { name: '카테고리 추가' }).last().click();
    await expect(nameInput(page)).toBeVisible();
  });
});

test.describe('순서 바꾸기', () => {
  test('키보드로 옮기고, 놓을 때 한 번만 저장한다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    const sent = await mockOrder(page, THREE);
    await page.goto(CATEGORIES);
    await handle(page, '공예').focus();
    await page.keyboard.press('Space');
    await page.keyboard.press('ArrowDown');
    await page.keyboard.press('ArrowDown');
    await expect(names(page)).toHaveText(['요리', '원예', '공예']);
    await expect(handle(page, '공예')).toBeFocused();
    expect(sent).toHaveLength(0);
    await page.keyboard.press('Space');

    await expect(page.getByRole('status').getByText('순서를 저장했습니다.')).toBeVisible();
    expect(sent.map((items) => items.map(({ id }) => id))).toEqual([[2, 3, 1]]);
    await expect(names(page)).toHaveText(['요리', '원예', '공예']);

    // 이어서 옮기면 새로 받은 version을 보냄
    await page.keyboard.press('Space');
    await page.keyboard.press('ArrowUp');
    await page.keyboard.press('Space');
    await expect.poll(() => sent[1]).toEqual([2, 1, 3].map((id) => ({ id, version: 1 })));
  });

  test('Esc를 누르면 원래 순서로 돌아가고 저장하지 않는다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    const sent = await mockOrder(page, THREE);
    await page.goto(CATEGORIES);
    await handle(page, '원예').focus();
    await page.keyboard.press('Space');
    await page.keyboard.press('ArrowUp');
    await expect(names(page)).toHaveText(['공예', '원예', '요리']);
    await page.keyboard.press('Escape');
    await expect(names(page)).toHaveText(['공예', '요리', '원예']);
    expect(sent).toHaveLength(0);
  });

  test('끌어서 옮긴다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    const sent = await mockOrder(page, THREE);
    await page.goto(CATEGORIES);
    await handle(page, '원예').dragTo(row(page, '공예'));
    await expect(names(page)).toHaveText(['원예', '공예', '요리']);
    await expect.poll(() => sent.map((items) => items.map(({ id }) => id))).toEqual([[3, 1, 2]]);
  });

  test('한 행을 고치는 동안에는 바꿀 수 없다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    await page.goto(CATEGORIES);
    await row(page, '요리').getByRole('button', { name: '수정' }).click();
    await expect(handle(page, '공예')).toBeDisabled();
    await expect(handle(page, '원예')).toBeDisabled();
    await page.getByRole('button', { name: '취소' }).click();
    await expect(handle(page, '공예')).toBeEnabled();
  });

  test('목록이 그 사이 바뀌었으면 원래 순서로 되돌리고 다시 불러오게 한다', async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }), ok({ items: [...THREE, category(4, '음악')] }));
    await mockApi(page, `${API}/order`, fail(409, 'CONFLICT_MODIFIED'));
    await page.goto(CATEGORIES);
    await handle(page, '공예').focus();
    await page.keyboard.press('Space');
    await page.keyboard.press('ArrowDown');
    await page.keyboard.press('Space');

    await expect(conflictNotice(page)).toBeVisible();
    await expect(names(page)).toHaveText(['공예', '요리', '원예']);
    await page.getByRole('button', { name: '최신 내용 불러오기' }).click();
    await expect(names(page)).toHaveText(['공예', '요리', '원예', '음악']);
    await expect(conflictNotice(page)).toBeHidden();
  });
});

test.describe('이탈 경고', () => {
  test.beforeEach(async ({ page }) => {
    await mockApi(page, API, ok({ items: THREE }));
    await mockApi(page, `${API}/2`, ok(category(2, '베이킹', { version: 1 })), ok(category(2, '제과', { version: 2 })));
    await page.goto('/admin');
    await page.goto(CATEGORIES);
  });

  test('고치는 중에 나가면 묻는다', async ({ page }) => {
    await row(page, '요리').getByRole('button', { name: '수정' }).click();
    await nameInput(page).fill('베이킹');
    await page.getByRole('link', { name: '대시보드' }).click();
    await leaveDialog(page).getByRole('button', { name: '머무르기' }).click();
    await expect(nameInput(page)).toHaveValue('베이킹');
    await page.getByRole('link', { name: '대시보드' }).click();
    await leaveDialog(page).getByRole('button', { name: '나가기' }).click();
    await expect(page).toHaveURL('/admin');
  });

  test('여러 번 고쳐 저장한 뒤에도 뒤로 가기 한 번으로 묻지 않고 나간다', async ({ page }) => {
    for (const [before, after] of [
      ['요리', '베이킹'],
      ['베이킹', '제과'],
    ]) {
      await row(page, before).getByRole('button', { name: '수정' }).click();
      await nameInput(page).fill(after);
      await page.getByRole('button', { name: '저장' }).click();
      await expect(names(page).nth(1)).toHaveText(after);
    }
    await page.goBack();
    await expect(page).toHaveURL('/admin');
  });
});

test.describe('가격 구간 관리', () => {
  const range = (id: number, lowerBound: number, upperBound: number | null, version = 0) => ({
    id,
    lowerBound,
    upperBound,
    version,
  });
  const LIST = { items: [range(1, 0, 1), range(2, 1, 30000), range(3, 30000, null)], gaps: [] };
  const lower = (page: Page) => page.getByRole('textbox', { name: '하한' });
  const upper = (page: Page) => page.getByRole('textbox', { name: '상한' });

  test('표시 문구를 보이고, 고친 뒤 생긴 빈틈을 알린다', async ({ page }) => {
    await mockApi(page, RANGES_API, ok(LIST));
    let body: unknown;
    await page.route(
      (url) => url.pathname === `${RANGES_API}/3`,
      (route) => {
        body = route.request().postDataJSON();
        return route.fulfill(
          ok({
            items: [LIST.items[0], LIST.items[1], range(3, 50000, null, 1)],
            gaps: [{ from: 30000, to: 50000 }],
          }),
        );
      },
    );
    await page.goto(RANGES);
    await expect(names(page)).toHaveText(['무료', '3만 원 미만', '3만 원 이상']);
    await expect(page.getByText(/어느 구간에도 들지 않는/)).toBeHidden();

    await row(page, '3만 원 이상').getByRole('button', { name: '수정' }).click();
    await expect(upper(page)).toHaveValue('');
    await lower(page).fill('50,000');
    await page.getByRole('button', { name: '저장' }).click();
    await expect(names(page)).toHaveText(['무료', '3만 원 미만', '5만 원 이상']);
    await expect(page.getByText(/어느 구간에도 들지 않는/)).toBeVisible();
    await expect(page.getByText('30,000원 이상 50,000원 미만')).toBeVisible();
    expect(body).toEqual({ lowerBound: 50000, upperBound: null, version: 0 });
  });

  test('금액은 넣는 대로 쉼표가 붙고, 중간을 고쳐도 커서가 그 자리에 남는다', async ({ page }) => {
    await mockApi(page, RANGES_API, ok(LIST));
    await page.goto(RANGES);
    await row(page, '3만 원 이상').getByRole('button', { name: '수정' }).click();
    await lower(page).fill('');
    await lower(page).pressSequentially('0a4500원0');
    await expect(lower(page)).toHaveValue('45,000');

    // 45,|000에서 쉼표 앞으로 간 뒤 숫자를 이어 넣고 지움
    await lower(page).press('Home');
    await lower(page).press('ArrowRight');
    await lower(page).pressSequentially('12');
    await expect(lower(page)).toHaveValue('4,125,000');
    await lower(page).press('Backspace');
    await lower(page).press('Backspace');
    await expect(lower(page)).toHaveValue('45,000');
    await lower(page).press('Delete');
    await lower(page).press('Delete');
    await lower(page).press('Delete');
    await expect(lower(page)).toHaveValue('400');
  });

  test('상한이 하한보다 크지 않으면 칸 아래에, 겹치면 고치던 행에 보인다', async ({ page }) => {
    await mockApi(page, RANGES_API, ok(LIST));
    await mockApi(page, `${RANGES_API}/2`, fail(422, 'PRICE_RANGE_OVERLAPPED', { message: '다른 가격 구간과 겹칩니다.' }));
    await page.goto(RANGES);
    await row(page, '3만 원 미만').getByRole('button', { name: '수정' }).click();
    await lower(page).fill('30000');
    await page.getByRole('button', { name: '저장' }).click();
    await expect(upper(page)).toHaveAccessibleDescription(/상한은 하한보다 커야 합니다/);

    await upper(page).fill('40000');
    await page.getByRole('button', { name: '저장' }).click();
    await expect(page.getByRole('row').getByRole('alert').getByText('다른 가격 구간과 겹칩니다.')).toBeVisible();
    await expect(upper(page)).toHaveValue('40,000');
  });
});
