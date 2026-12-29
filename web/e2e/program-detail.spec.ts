import { randomUUID } from 'node:crypto';

import { expect, test } from '@playwright/test';

import { button } from './members';
import { mockApi, ok } from './mockApi';
import { dayAfter, hideProgram, openPrograms, publishProgram } from './programs';

test('목록에서 상세를 열고 돌아오면 조건과 자리가 남고, 비공개로 바뀌면 안내한다', async ({ page, browser }) => {
  test.setTimeout(150_000);
  const title = `상세${randomUUID().slice(0, 8)}`;
  await openPrograms(page, browser);
  const id = await publishProgram(page, { title, level: '입문', price: 45_000, startDate: dayAfter(5) });

  const list = `/programs?keyword=${encodeURIComponent(title)}`;
  // 카드 한 장으로도 스크롤이 생기는 크기
  await page.setViewportSize({ width: 390, height: 400 });
  await page.goto(list);
  await expect(page.getByText('1개', { exact: true })).toBeVisible();
  // Playwright가 누르기 전에 카드가 보이도록 스크롤하므로, 누른 순간의 자리를 적어 둠
  await page.evaluate(() => {
    const leave = () => Object.assign(window, { leftAt: window.scrollY });
    window.addEventListener('click', leave, { capture: true, once: true });
  });
  await page.getByRole('link', { name: title }).click();
  await expect(page).toHaveURL(`/programs/${id}`);
  await expect(page.getByRole('heading', { name: title, level: 1 })).toBeVisible();
  await expect(page.getByText('45,000원', { exact: true })).toBeVisible();
  // 닫힌 "크게 보기" 창에도 같은 주소가 있음
  await expect(page.getByText(/^서울특별시 중구 세종대로 110/).filter({ visible: true })).toBeVisible();
  await page.getByText('10자리 남음').click();
  await expect(page.getByRole('radio', { name: /10자리 남음/ })).toBeChecked();

  await page.goBack();
  await expect(page).toHaveURL(list);
  const leftAt = await page.evaluate(() => (window as unknown as { leftAt: number }).leftAt);
  expect(leftAt).toBeGreaterThan(0);
  await expect.poll(() => page.evaluate(() => window.scrollY)).toBe(leftAt);

  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto('/host/programs');
  await hideProgram(page, title);
  await page.goto(`/programs/${id}`);
  await expect(page.getByRole('heading', { name: '지금은 볼 수 없는 프로그램이에요' })).toBeVisible();
  await expect(page.getByRole('link', { name: '홈으로' })).toBeVisible();
  await page.getByRole('link', { name: '같은 카테고리 보기' }).click();
  await expect(page).toHaveURL(/\/programs\?categoryId=\d+$/);
});

for (const address of ['/programs/999999999', '/programs/abc', '/programs/0']) {
  test(`${address}는 E-01을 보인다`, async ({ page }) => {
    await page.goto(address);
    await expect(page.getByRole('heading', { name: '페이지를 찾을 수 없어요' })).toBeVisible();
  });
}

test.describe('일정과 공유', () => {
  // 정원이 찬 일정은 예약이 있어야 생기므로 서버의 답을 흉내 낸다
  const program = (schedules: unknown[]) =>
    ok({
      id: 7,
      title: '4주 도자기 정규반',
      intro: '컵과 접시를 차례로 만들어요.',
      images: [{ url: '/none.jpg', width: 1600, height: 1200 }],
      previewImageUrl: '/none.jpg',
      category: { id: 1, name: '공예', icon: 'AMPHORA' },
      type: 'SINGLE',
      level: 'BEGINNER',
      durationMinutes: 150,
      price: 0,
      confirmMode: 'APPROVAL',
      maxPartySize: 4,
      inclusions: null,
      materials: null,
      place: { roadAddress: '서울특별시 마포구 와우산로 94', detailAddress: '2층', regionName: '마포구' },
      host: {
        id: 3,
        activityName: '흙과손',
        intro: '도자기 공방이에요.',
        profileImageUrl: null,
        activeSince: '2026-12',
        spaceImageUrls: [],
      },
      schedules,
    });
  const schedule = (id: number, status = 'OPEN') => ({
    id,
    status,
    remainingSeats: status === 'SOLD_OUT' ? 0 : 3,
    sessions: [`2099-01-0${id}T14:00:00+09:00`],
  });

  test('마감된 일정은 고를 수 없고, 휴대폰 폭은 5개를 넘으면 더 보기로 펼친다', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 800 });
    const schedules = [schedule(1, 'CLOSED'), schedule(2, 'SOLD_OUT'), ...[3, 4, 5, 6].map((id) => schedule(id))];
    await mockApi(page, '/api/programs/7', program(schedules));
    await page.goto('/programs/7');
    await expect(page.getByRole('radio')).toHaveCount(5);
    await expect(page.getByRole('radio', { name: /예약 마감/ })).toBeDisabled();
    await expect(page.getByRole('radio', { name: /정원 마감/ })).toBeDisabled();
    await button(page, '더 보기').click();
    await expect(page.getByRole('radio')).toHaveCount(6);
    await expect(button(page, '더 보기')).toHaveCount(0);
  });

  test('일정이 없으면 안내하고, 링크를 복사하지 못하면 방법을 알린다', async ({ page }) => {
    await page.addInitScript(() => {
      const copied: string[] = [];
      Object.assign(window, { copied });
      Object.defineProperty(navigator, 'clipboard', {
        value: {
          // 처음 한 번만 되는 클립보드
          writeText: async (text: string) => {
            if (copied.push(text) > 1) {
              throw new DOMException('막힘', 'NotAllowedError');
            }
          },
        },
      });
    });
    await mockApi(page, '/api/programs/7', program([]));
    await page.goto('/programs/7');
    await expect(page.getByText('지금 신청할 수 있는 일정이 없어요')).toBeVisible();
    await expect(page.getByRole('radio')).toHaveCount(0);

    await button(page, '공유').click();
    await button(page, '링크 복사').click();
    await expect(page.getByText('링크를 복사했어요.')).toBeVisible();
    expect(await page.evaluate(() => (window as unknown as { copied: string[] }).copied)).toEqual([
      new URL('/programs/7', page.url()).href,
    ]);
    await button(page, '공유').click();
    await button(page, '링크 복사').click();
    await expect(page.getByText('링크를 복사하지 못했어요. 주소창의 주소를 복사해 주세요.')).toBeVisible();
  });
});
