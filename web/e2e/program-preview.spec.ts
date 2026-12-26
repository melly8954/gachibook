import { randomUUID } from 'node:crypto';

import { expect, test, type APIRequestContext } from '@playwright/test';

import { dayAfter, hideProgram, openPrograms, publishProgram } from './programs';

/** 미리보기 수집기가 보내는 이름 (007 research R12) */
const COLLECTORS = {
  일반: 'facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)',
  카카오톡: 'facebookexternalhit/1.1; kakaotalk-scrap/1.0; +https://devtalk.kakao.com/t/scrap/33984',
};

/** 수집기처럼 스크립트를 돌리지 않고 받은 첫 HTML의 head에서 미리보기 값을 읽는다 */
async function preview(request: APIRequestContext, id: string, userAgent: string) {
  const response = await request.get(`/programs/${id}`, { headers: { 'User-Agent': userAgent } });
  const html = await response.text();
  const head = html.slice(0, html.indexOf('</head>'));
  const read = (name: string) => head.match(new RegExp(`<meta property="og:${name}" content="([^"]*)"`))?.[1];
  return { html, title: read('title'), description: read('description'), image: read('image') };
}

test('링크 미리보기에 제목, 사진, 가격과 지역이 있고, 볼 수 없으면 기본 미리보기다', async ({ page, browser, request }) => {
  test.setTimeout(180_000);
  const paid = `미리보기${randomUUID().slice(0, 8)}`;
  const free = `무료${randomUUID().slice(0, 8)}`;
  await openPrograms(page, browser);
  const paidId = await publishProgram(page, { title: paid, level: '입문', price: 45_000, startDate: dayAfter(5) });
  const freeId = await publishProgram(page, { title: free, level: '입문', price: 0, startDate: dayAfter(5) });

  for (const [name, userAgent] of Object.entries(COLLECTORS)) {
    await test.step(`${name} 수집기`, async () => {
      const found = await preview(request, paidId, userAgent);
      expect(found).toMatchObject({ title: paid, description: '45,000원 · 중구' });
      expect(found.image).toMatch(/^https?:\/\/.+-800\.jpg$/);
    });
  }
  expect((await preview(request, freeId, COLLECTORS.카카오톡)).description).toBe('무료 · 중구');

  await hideProgram(page, paid);
  const hidden = await preview(request, paidId, COLLECTORS.카카오톡);
  expect(hidden.title).toBe('가치북');
  expect(hidden.image).toBeUndefined();
  expect(hidden.html).not.toContain(paid);
});
