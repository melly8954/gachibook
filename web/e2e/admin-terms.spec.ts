import { expect, test, type Page, type Request } from '@playwright/test';

import { fail, mockApi, mockOperatorLogin, ok } from './mockApi';

const LIST = '/admin/terms';
const API = '/api/admin/terms';

type Status = 'UPCOMING' | 'CURRENT' | 'PREVIOUS';

const version = (id: number, versionNo: number, status: Status, effectiveDate: string, extra = {}) => ({
  id,
  type: 'TERMS_OF_SERVICE',
  versionNo,
  status,
  effectiveDate,
  body: '# 가치북 이용약관\n\n처음 내용',
  version: 0,
  ...extra,
});
const UPCOMING = version(14, 3, 'UPCOMING', '2027-02-01');
const CURRENT = version(12, 2, 'CURRENT', '2026-11-01');
const PREVIOUS = version(11, 1, 'PREVIOUS', '2026-09-01');

const paged = (items: unknown[], totalElements = items.length) =>
  ok({ items, page: 1, size: 10, totalElements, totalPages: Math.ceil(totalElements / 10) });

/** 목록과 등록은 경로가 같아 메서드로 나눈다. 보낸 요청을 모아 돌려준다 */
async function mockList(page: Page, items: () => unknown[], onCreate = () => ok(UPCOMING), total?: number) {
  const requests: Request[] = [];
  await page.route(
    (url) => url.pathname === API,
    (route) => {
      requests.push(route.request());
      return route.fulfill(route.request().method() === 'POST' ? onCreate() : paged(items(), total));
    },
  );
  return requests;
}

/** 버전 하나의 조회와, 수정·삭제의 응답을 흉내 낸다 */
async function mockDetail(page: Page, detail: () => { id: number }, onChange = () => ok(null)) {
  const changes: Request[] = [];
  await page.route(
    (url) => url.pathname === `${API}/${detail().id}`,
    (route) => {
      if (route.request().method() === 'GET') {
        return route.fulfill(ok(detail()));
      }
      changes.push(route.request());
      return route.fulfill(onChange());
    },
  );
  return changes;
}

const body = (page: Page) => page.getByRole('textbox', { name: '본문' });
const date = (page: Page) => page.getByLabel('시행일');
const preview = (page: Page) => page.getByRole('region', { name: '미리보기' });
const row = (page: Page, name: string) => page.getByRole('row').filter({ hasText: name });

test.beforeEach(async ({ page }) => {
  await mockOperatorLogin(page);
  // KST로는 이미 2027년 1월 1일
  await page.clock.setFixedTime('2026-12-31T16:00:00Z');
});

test('종류 탭과 페이지를 주소에 담고 버전, 시행일, 상태를 보인다', async ({ page }) => {
  const requests = await mockList(page, () => [UPCOMING, CURRENT, PREVIOUS], undefined, 11);
  await page.goto(LIST);
  await expect(row(page, 'v3')).toContainText('2027-02-01');
  await expect(row(page, 'v3')).toContainText('시행 예정');
  await expect(row(page, 'v2')).toContainText('현재');
  await expect(row(page, 'v1')).toContainText('이전');

  await page.getByRole('button', { name: '2쪽' }).click();
  await expect(page).toHaveURL(/page=2/);

  const tabs = page.getByRole('navigation', { name: '약관 종류' });
  await tabs.getByRole('link', { name: '개인정보처리방침' }).click();
  await expect(page).toHaveURL(`${LIST}?type=PRIVACY_POLICY`);
  await expect(tabs.getByRole('link', { name: '개인정보처리방침' })).toHaveAttribute('aria-current', 'page');
  await expect(page.getByRole('link', { name: '새 버전 등록' })).toHaveAttribute('href', `${LIST}/new?type=PRIVACY_POLICY`);
  await expect.poll(() => new URL(requests.at(-1)?.url() ?? '').searchParams.get('type')).toBe('PRIVACY_POLICY');

  await page.goBack();
  await expect(page).toHaveURL(/page=2/);
});

test('본문을 쓰면 미리보기가 바뀌고, 등록하면 목록에 시행 예정으로 보인다', async ({ page }) => {
  let created = false;
  const requests = await mockList(
    page,
    () => (created ? [UPCOMING, CURRENT] : [CURRENT]),
    () => {
      created = true;
      return ok(UPCOMING);
    },
  );
  await page.goto(`${LIST}/new?type=TERMS_OF_SERVICE`);
  await body(page).fill('# 새 약관\n\n**중요한** 내용 <script>alert(1)</script>');
  await expect(preview(page).getByRole('heading', { name: '새 약관' })).toBeVisible();
  await expect(preview(page).getByText('중요한')).toHaveCSS('font-weight', '700');
  await expect(preview(page).getByText('alert')).toHaveCount(0);

  await expect(date(page)).toHaveAttribute('min', '2027-01-08');
  await date(page).fill('2027-01-07');
  await page.getByRole('button', { name: '등록' }).click();
  await expect(page.getByText('시행일은 2027-01-08부터 고를 수 있습니다.')).toBeVisible();
  await date(page).fill('2027-01-08');
  await page.getByRole('button', { name: '등록' }).click();

  await expect(page).toHaveURL(`${LIST}?type=TERMS_OF_SERVICE`);
  await expect(row(page, 'v3')).toContainText('시행 예정');
  expect(requests.find((request) => request.method() === 'POST')?.postDataJSON()).toEqual({
    type: 'TERMS_OF_SERVICE',
    body: '# 새 약관\n\n**중요한** 내용 <script>alert(1)</script>',
    effectiveDate: '2027-01-08',
  });
});

test('시행 예정이 이미 있으면 쓰기 전에 그 버전의 수정으로 안내한다', async ({ page }) => {
  await mockList(page, () => [UPCOMING, CURRENT]);
  await mockDetail(page, () => UPCOMING);
  await page.goto(`${LIST}/new?type=TERMS_OF_SERVICE`);
  await page.getByRole('link', { name: '시행 예정 버전 수정' }).click();
  await expect(page).toHaveURL(`${LIST}/14/edit`);
  await expect(body(page)).toHaveValue(UPCOMING.body);
});

test('쓰는 사이 시행 예정이 생겨 거절되면 입력을 둔 채 안내한다', async ({ page }) => {
  await mockList(
    page,
    () => [CURRENT],
    () => fail(422, 'TERMS_UPCOMING_EXISTS', { details: { upcomingId: 14 } }),
  );
  await page.goto(`${LIST}/new?type=TERMS_OF_SERVICE`);
  await body(page).fill('새 내용');
  await date(page).fill('2027-02-01');
  await page.getByRole('button', { name: '등록' }).click();
  await expect(page.getByRole('link', { name: '시행 예정 버전 수정' })).toHaveAttribute('href', `${LIST}/14/edit`);
  await expect(body(page)).toHaveValue('새 내용');
});

test('시행 예정 버전을 고친다', async ({ page }) => {
  const changes = await mockDetail(
    page,
    () => UPCOMING,
    () => ok({ ...UPCOMING, body: '고친 내용', version: 1 }),
  );
  await page.goto(`${LIST}/14`);
  await page.getByRole('link', { name: '수정' }).click();
  await body(page).fill('고친 내용');
  await page.getByRole('button', { name: '저장' }).click();
  await expect(page).toHaveURL(`${LIST}/14`);
  expect(changes[0].postDataJSON()).toEqual({ body: '고친 내용', effectiveDate: '2027-02-01', version: 0 });
});

test('고치는 사이 다른 사용자가 먼저 고쳤으면 입력을 남기고, 나가려 하면 묻는다', async ({ page }) => {
  await mockDetail(
    page,
    () => UPCOMING,
    () => fail(409, 'CONFLICT_MODIFIED'),
  );
  await page.goto(`${LIST}/14/edit`);
  await body(page).fill('고친 내용');
  await page.getByRole('button', { name: '저장' }).click();
  await expect(page.getByText('다른 사용자가 먼저 수정했습니다.')).toBeVisible();
  await expect(body(page)).toHaveValue('고친 내용');

  await page.getByRole('link', { name: '취소' }).click();
  await expect(page.getByRole('dialog', { name: '이 화면에서 나가시겠습니까' })).toBeVisible();
});

test('삭제는 확인 창을 거친다', async ({ page }) => {
  await mockList(page, () => [CURRENT]);
  const changes = await mockDetail(page, () => UPCOMING);
  await page.goto(`${LIST}/14`);
  await page.getByRole('button', { name: '삭제' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('button', { name: '닫기' }).click();
  expect(changes).toHaveLength(0);

  await page.getByRole('button', { name: '삭제' }).click();
  await dialog.getByRole('button', { name: '삭제' }).click();
  await expect(page).toHaveURL(`${LIST}?type=TERMS_OF_SERVICE`);
  expect(changes[0].method()).toBe('DELETE');
  expect(new URL(changes[0].url()).search).toBe('?version=0');
});

test('삭제하려는 사이 시행됐으면 안내하고 상세를 다시 불러온다', async ({ page }) => {
  let effective = false;
  await mockDetail(
    page,
    () => (effective ? { ...UPCOMING, status: 'CURRENT' } : UPCOMING),
    () => {
      effective = true;
      return fail(422, 'TERMS_ALREADY_EFFECTIVE', { message: '이미 시행된 버전입니다.' });
    },
  );
  await page.goto(`${LIST}/14`);
  await page.getByRole('button', { name: '삭제' }).click();
  await page.getByRole('dialog').getByRole('button', { name: '삭제' }).click();
  await expect(page.getByText('이미 시행된 버전입니다.')).toBeVisible();
  await expect(page.getByRole('button', { name: '삭제' })).toHaveCount(0);
  await expect(page.getByRole('link', { name: '수정' })).toHaveCount(0);
});

test('시행된 버전은 읽기만 하고, 수정 주소로 들어와도 상세로 간다', async ({ page }) => {
  await mockDetail(page, () => CURRENT);
  await page.goto(`${LIST}/12/edit`);
  await expect(page).toHaveURL(`${LIST}/12`);
  await expect(page.getByRole('heading', { name: '이용약관 v2' })).toBeVisible();
  await expect(page.getByText('처음 내용')).toBeVisible();
  await expect(page.getByRole('link', { name: '수정' })).toHaveCount(0);
});

test('없는 버전과 잘못된 번호는 E-01이다', async ({ page }) => {
  await mockApi(page, `${API}/99`, fail(404, 'NOT_FOUND'));
  for (const path of ['99', 'abc', 'abc/edit']) {
    await page.goto(`${LIST}/${path}`);
    await expect(page.getByRole('heading', { name: '페이지를 찾을 수 없습니다' })).toBeVisible();
  }
});
