import type { Page } from '@playwright/test';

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

/** 화면이 부르는 API 하나의 응답을 흉내 낸다. 부를 때마다 다음 응답을 주고, 마지막 응답은 되풀이한다 */
export async function mockApi(page: Page, path: string, ...responses: MockResponse[]) {
  let calls = 0;
  await page.route(
    (url) => url.pathname === path,
    (route) => route.fulfill(responses[Math.min(calls++, responses.length - 1)]),
  );
}
