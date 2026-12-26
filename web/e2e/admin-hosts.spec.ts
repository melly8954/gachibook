import { expect, test, type Page, type Request } from '@playwright/test';

import { fail, mockApi, mockOperatorLogin, ok } from './mockApi';

const REVIEWS = '/admin/host-reviews';
const HOSTS = '/admin/hosts';

const INFO = {
  kind: 'BUSINESS',
  activityName: '흙과손',
  intro: '마포에서 5년째 도자기 공방을 운영합니다.\n처음 흙을 만지는 분을 위한 수업을 엽니다.',
  phone: '0212345678',
  businessName: '흙과손 공방',
  businessNumber: '1234567890',
};
const ONBOARDING = {
  id: 7,
  type: 'ONBOARDING',
  status: 'PENDING',
  memberId: 3,
  memberName: '한도예',
  requestedAt: '2026-12-20T01:12:00Z',
  rejectReason: null,
  version: 0,
  content: INFO,
  returning: true,
  activityName: null,
  previousActivityName: null,
  nameHistory: null,
};
const NAME_CHANGE = {
  ...ONBOARDING,
  id: 8,
  type: 'NAME_CHANGE',
  content: null,
  returning: null,
  activityName: '흙과손공방',
  previousActivityName: '흙과손',
  nameHistory: [
    { previousActivityName: '흙손', activityName: '흙과손', operatorName: '김운영', reviewedAt: '2026-11-25T03:00:00Z' },
  ],
};
const HOST = {
  ...INFO,
  memberId: 3,
  memberName: '한도예',
  status: 'ACTIVE',
  approvedAt: '2026-12-15T16:00:00Z',
  profileImage: null,
  publicProgramCount: 2,
  suspensions: [] as unknown[],
  nameHistory: NAME_CHANGE.nameHistory,
};

const paged = (items: unknown[]) => ok({ items, page: 1, size: 10, totalElements: items.length, totalPages: 1 });

/** 상세 하나와 그 처리 API를 흉내 낸다. 보낸 처리 요청을 모아 돌려준다 */
async function mockDetail(page: Page, api: string, detail: () => unknown, onProcess: () => ReturnType<typeof ok>) {
  const requests: Request[] = [];
  await page.route(
    (url) => url.pathname === api,
    (route) => route.fulfill(ok(detail())),
  );
  await page.route(
    (url) => url.pathname.startsWith(`${api}/`),
    (route) => {
      requests.push(route.request());
      return route.fulfill(onProcess());
    },
  );
  return requests;
}

const button = (page: Page, name: string) => page.getByRole('button', { name, exact: true });
const dialog = (page: Page) => page.getByRole('dialog');

test.beforeEach(async ({ page }) => {
  await mockOperatorLogin(page);
});

test('심사 목록에서 상세로 가고, 사유를 적어 반려하면 상세와 대기 건수를 다시 읽는다', async ({ page }) => {
  let review = { ...ONBOARDING } as Record<string, unknown>;
  await mockApi(page, '/api/admin/host-reviews/pending-count', ok({ count: 2 }));
  await mockApi(
    page,
    '/api/admin/host-reviews',
    paged([{ ...ONBOARDING, activityName: '흙과손' }, { ...NAME_CHANGE, memberName: '오브루' }]),
  );
  const requests = await mockDetail(page, '/api/admin/host-reviews/7', () => review, () => {
    review = { ...review, status: 'REJECTED', rejectReason: '소개를 더 적어 주십시오.', version: 1 };
    return ok(null);
  });
  await page.goto(REVIEWS);
  await expect(page.getByRole('link', { name: '입점 신청 심사 대기 2 건' })).toBeVisible();
  await expect(page.getByRole('row').filter({ hasText: '흙과손 → 흙과손공방' })).toContainText('활동명 변경');

  await page.getByRole('link', { name: '흙과손', exact: true }).click();
  await expect(page.getByText('입점 신청 (다시 입점)')).toBeVisible();
  await expect(page.getByText('02-1234-5678')).toBeVisible();
  await expect(page.getByText('123-45-67890')).toBeVisible();

  await mockApi(page, '/api/admin/host-reviews/pending-count', ok({ count: 1 }));
  await button(page, '반려').click();
  await dialog(page).getByRole('button', { name: '반려', exact: true }).click();
  await expect(dialog(page).getByText('반려 사유는 1~500자로 입력하십시오.')).toBeVisible();
  expect(requests).toHaveLength(0);

  await dialog(page).getByLabel('반려 사유').fill('  소개를 더 적어 주십시오. ');
  await dialog(page).getByRole('button', { name: '반려', exact: true }).click();
  await expect(page.getByText('입점 신청을 반려했습니다.')).toBeVisible();
  await expect(dialog(page)).toBeHidden();
  await expect(page.getByText('소개를 더 적어 주십시오.')).toBeVisible();
  await expect(button(page, '승인')).toHaveCount(0);
  await expect(page.getByRole('link', { name: '입점 신청 심사 대기 1 건' })).toBeVisible();
  expect(new URL(requests[0].url()).pathname).toBe('/api/admin/host-reviews/7/rejection');
  expect(requests[0].postDataJSON()).toEqual({ version: 0, reason: '소개를 더 적어 주십시오.' });
});

test('심사하는 동안 요청한 활동명이 바뀌었으면 최신 내용을 불러온 뒤 승인한다', async ({ page }) => {
  let review = { ...NAME_CHANGE };
  let answer = fail(409, 'CONFLICT_MODIFIED');
  const requests = await mockDetail(page, '/api/admin/host-reviews/8', () => review, () => answer);
  await page.goto(`${REVIEWS}/8`);
  await expect(page.getByRole('row').filter({ hasText: '김운영' })).toContainText('2026-11-25 12:00');

  await button(page, '승인').click();
  await expect(page.getByText('심사하는 동안 요청 내용이 바뀌었습니다.')).toBeVisible();
  review = { ...review, activityName: '흙손공방', version: 1 };
  await button(page, '최신 내용 불러오기').click();
  await expect(page.getByRole('definition').filter({ hasText: '흙손공방' })).toBeVisible();
  await expect(page.getByText('심사하는 동안 요청 내용이 바뀌었습니다.')).toBeHidden();

  answer = ok(null);
  await button(page, '승인').click();
  await expect(page.getByText('활동명 변경을 승인했습니다.')).toBeVisible();
  expect(requests.map((request) => request.postDataJSON())).toEqual([{ version: 0 }, { version: 1 }]);
});

test('다른 운영자가 먼저 처리했으면 현재 상태를 알리고 상세를 다시 읽는다', async ({ page }) => {
  let review = { ...ONBOARDING };
  await mockDetail(page, '/api/admin/host-reviews/7', () => review, () => {
    review = { ...review, status: 'APPROVED', version: 1 };
    return fail(409, 'ALREADY_PROCESSED', { details: { currentStatus: 'APPROVED' } });
  });
  await page.goto(`${REVIEWS}/7`);
  await button(page, '승인').click();
  await expect(page.getByText('이미 처리되었습니다. 현재 상태: 승인')).toBeVisible();
  await expect(button(page, '승인')).toHaveCount(0);
});

test('호스트를 정지하면 사유와 이력이 보이고, 해제할 수 있다', async ({ page }) => {
  let host = { ...HOST };
  let failing = true;
  await mockApi(page, '/api/admin/hosts', paged([{ ...HOST, maskedPhone: '02-****-5678' }]));
  const requests = await mockDetail(page, '/api/admin/hosts/3', () => host, () => {
    if (failing) {
      failing = false;
      return fail(500, 'INTERNAL_ERROR');
    }
    const suspend = host.status === 'ACTIVE';
    const item = {
      action: suspend ? 'SUSPENDED' : 'RELEASED',
      reason: suspend ? '예약 손님의 연락 두절 신고' : null,
      operatorName: '박운영',
      createdAt: `2026-12-2${host.suspensions.length}T05:00:00Z`,
    };
    host = { ...host, status: suspend ? 'SUSPENDED' : 'ACTIVE', suspensions: [item, ...host.suspensions] };
    return ok(null);
  });
  const program = (id: number, title: string, status: string) => ({ id, title, status, createdAt: '2026-12-20T01:00:00Z' });
  const programs = (status: string) => paged([program(1, '원데이 클래스', status), program(2, '정규반', status)]);
  await mockApi(page, '/api/admin/hosts/3/programs', programs('PUBLIC'));
  await page.goto(HOSTS);
  const listed = page.getByRole('row').filter({ hasText: '02-****-5678' });
  await expect(listed).toContainText('2026-12-16');
  await expect(listed).toContainText('2개');
  await page.getByRole('link', { name: '흙과손' }).click();
  const programRow = page.getByRole('region', { name: '프로그램' }).getByRole('row').filter({ hasText: '정규반' });
  await expect(programRow).toContainText('공개');

  await mockApi(page, '/api/admin/hosts/3/programs', programs('PRIVATE'));
  await button(page, '활동 정지').click();
  await expect(dialog(page).getByText('공개 프로그램 2개가 비공개로 바뀝니다.')).toBeVisible();
  await dialog(page).getByLabel('정지 사유').fill('예약 손님의 연락 두절 신고');
  await dialog(page).getByRole('button', { name: '활동 정지' }).click();
  await expect(dialog(page)).toBeHidden();
  // 실패 안내는 닫을 때까지 남음 (ui-design 7장)
  await page.getByRole('alert').getByRole('button', { name: '닫기' }).click();
  // 실패해도 쓰던 사유가 남음
  await button(page, '활동 정지').click();
  await expect(dialog(page).getByLabel('정지 사유')).toHaveValue('예약 손님의 연락 두절 신고');
  await dialog(page).getByRole('button', { name: '활동 정지' }).click();

  await expect(page.getByText('활동 정지 중입니다.')).toBeVisible();
  await expect(programRow).toContainText('비공개');
  await expect(page.getByText('사유: 예약 손님의 연락 두절 신고')).toBeVisible();
  await button(page, '정지 해제').click();
  await expect(page.getByText('활동 정지를 해제했습니다.')).toBeVisible();
  await expect(page.getByText('활동 정지 중입니다.')).toBeHidden();
  await expect(page.getByRole('row').filter({ hasText: '해제' })).toContainText('박운영');
  expect(requests).toHaveLength(3);

  // 다시 정지할 때는 지난 사유가 남지 않음
  await button(page, '활동 정지').click();
  await expect(dialog(page).getByLabel('정지 사유')).toHaveValue('');
});
