import type { BrowserContext, Page } from '@playwright/test';

type MockResponse = { status: number; json: unknown };

export const ok = (data: unknown): MockResponse => ({ status: 200, json: { success: true, data, error: null } });

export const fail = (status: number, code: string, extra: Record<string, unknown> = {}): MockResponse => ({
  status,
  json: {
    success: false,
    data: null,
    error: { code, message: '서버가 준 안내예요.', fieldErrors: null, details: null, traceId: '0123456789abcdef', ...extra },
  },
});

/** 최고 관리자로 관리자 콘솔에 로그인한 것처럼 답한다 */
export async function mockOperatorLogin(page: Page) {
  await mockApi(page, '/api/admin/auth/session', ok({ stage: 'ACTIVE' }));
  // 백오피스 메뉴가 콘솔의 모든 화면에서 부름
  await mockApi(page, '/api/admin/host-reviews/pending-count', ok({ count: 0 }));
  await mockApi(
    page,
    '/api/admin/me',
    ok({
      id: 1,
      name: '박운영',
      email: 'ops@gachibook.example',
      roles: ['SUPER_ADMIN'],
      otpEnrolled: true,
      menuGroups: ['BACKOFFICE', 'CMS', 'SYSTEM'],
    }),
  );
}

/** 호스트로 호스트 센터에 로그인한 것처럼 답한다 */
export async function mockHostLogin(page: Page) {
  await mockApi(page, '/api/host/me', ok({ activityName: '흙과손', status: 'ACTIVE', suspension: null }));
  // 왼쪽 메뉴의 계정 버튼이 호스트 센터의 모든 화면에서 부름
  await mockApi(page, '/api/host/profile', ok({ activityName: '흙과손', profileImage: null, spaceImages: [] }));
  await mockApi(page, '/api/host/bookings/pending-count', ok({ count: 0 }));
}

/** 화면이 부르는 API 하나의 응답을 흉내 낸다. 부를 때마다 다음 응답을 주고, 마지막 응답은 되풀이한다 */
export async function mockApi(page: Page | BrowserContext, path: string, ...responses: MockResponse[]) {
  let calls = 0;
  await page.route(
    (url) => url.pathname === path,
    (route) => route.fulfill(responses[Math.min(calls++, responses.length - 1)]),
  );
}
