import { randomUUID } from 'node:crypto';

import { expect, test, type Page } from '@playwright/test';

import { button } from './members';
import { dayAfter, openPrograms, publishProgram } from './programs';

/** 두 브라우저와 다른 테스트가 같은 DB를 쓰므로, 이 테스트의 프로그램만 찾게 제목에 넣는 낱말 */
const newWord = () => `검색${randomUUID().slice(0, 8)}`;

const cards = (page: Page) => page.getByRole('main').getByRole('listitem').getByRole('heading');

async function search(page: Page, keyword: string) {
  await page.getByRole('searchbox').fill(keyword);
  await page.getByRole('searchbox').press('Enter');
}

/** 필터 칩을 열어 값 하나를 켜고 닫는다 */
async function check(page: Page, filter: string, option: string) {
  await page.getByRole('button', { name: filter }).click();
  const panel = page.getByRole('dialog', { name: filter });
  await panel.getByRole('checkbox', { name: option, exact: true }).check();
  await panel.getByRole('button', { name: '닫기' }).click();
  await expect(panel).toBeHidden();
}

test('검색하고 필터와 정렬을 바꾸며, 다녀와도 조건과 자리가 남는다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const word = newWord();
  const wheel = `${word} 물레`;
  const pinch = `${word} 핀칭`;
  await openPrograms(page, browser);
  await publishProgram(page, { title: wheel, level: '초급', price: 50_000, startDate: dayAfter(5) });
  await publishProgram(page, { title: pinch, level: '입문', price: 0, startDate: dayAfter(9) });

  await page.goto('/');
  await page.getByRole('link', { name: '프로그램', exact: true }).click();
  await expect(page).toHaveURL('/programs');

  await test.step('여러 단어를 모두 포함한 것만 가까운 일정순으로 나온다', async () => {
    await search(page, word);
    await expect(page.getByText('2개', { exact: true })).toBeVisible();
    await expect(cards(page)).toHaveText([wheel, pinch]);
    await search(page, `핀칭 ${word}`);
    await expect(page.getByText('1개', { exact: true })).toBeVisible();
    await expect(cards(page)).toHaveText([pinch]);
  });

  await test.step('최근 검색어로 다시 검색하고 지운다', async () => {
    // 최근 검색어는 칸이 비어 있을 때만 보임
    await page.getByRole('searchbox').fill('');
    await button(page, word).click();
    await expect(cards(page)).toHaveCount(2);
    await page.getByRole('searchbox').fill('');
    await button(page, `핀칭 ${word} 지우기`).click();
    await expect(button(page, `핀칭 ${word}`)).toHaveCount(0);
    await button(page, '모두 지우기').click();
    await expect(page.getByText('최근 검색어')).toHaveCount(0);
    await search(page, word);
    await expect(cards(page)).toHaveCount(2);
  });

  await test.step('건 조건을 보이고 하나씩 해제하며, 초기화는 정렬만 남긴다', async () => {
    await check(page, '난이도', '입문');
    await expect(cards(page)).toHaveText([pinch]);
    await page.getByRole('button', { name: '지역' }).click();
    const region = page.getByRole('dialog', { name: '지역' });
    await region.getByRole('button', { name: '서울' }).click();
    await region.getByRole('checkbox', { name: '중구', exact: true }).check();
    await region.getByRole('button', { name: '닫기' }).click();
    await expect(button(page, '서울 중구 해제')).toBeVisible();
    await expect(page.getByText('1개', { exact: true })).toBeVisible();

    await button(page, '입문 해제').click();
    await expect(cards(page)).toHaveText([wheel, pinch]);
    await page.getByRole('combobox', { name: '정렬' }).selectOption('가격 낮은순');
    await expect(page.getByText('2개', { exact: true })).toBeVisible();
    await expect(cards(page)).toHaveText([pinch, wheel]);

    await button(page, '조건 초기화').click();
    await expect(page).toHaveURL(/\/programs\?sort=price%2Casc$/);
    await expect(page.getByRole('searchbox')).toHaveValue('');
  });

  await test.step('다른 화면에 다녀오면 보던 자리이고, 조건을 바꾸면 처음부터 보인다', async () => {
    await search(page, word);
    await expect(cards(page)).toHaveCount(2);
    // 카드 두 장으로도 스크롤이 생기는 크기
    await page.setViewportSize({ width: 390, height: 500 });
    await cards(page).last().scrollIntoViewIfNeeded();
    await page.evaluate(() => window.scrollTo(0, 300));
    await expect.poll(() => page.evaluate(() => window.scrollY)).toBe(300);
    await page.getByRole('link', { name: '내 정보' }).last().click();
    await expect(page).toHaveURL('/me');
    await page.goBack();
    await expect(page.getByText('2개', { exact: true })).toBeAttached();
    await expect.poll(() => page.evaluate(() => window.scrollY)).toBe(300);

    // 화면 밖의 고르기 칸을 화면으로 옮기지 않고 바꿔야 자리가 그대로 남음
    await page.getByRole('combobox', { name: '정렬' }).evaluate((select: HTMLSelectElement) => {
      select.value = 'price,desc';
      select.dispatchEvent(new Event('change', { bubbles: true }));
    });
    await expect(page.getByText('2개', { exact: true })).toBeVisible();
    expect(await page.evaluate(() => window.scrollY)).toBe(0);
    await expect(cards(page)).toHaveText([wheel, pinch]);
  });
});

test('저장이 막힌 브라우저에서도 검색하고, 결과가 없으면 조건을 바꾸라고 안내한다', async ({ page }) => {
  await page.addInitScript(() => {
    for (const name of ['localStorage', 'sessionStorage']) {
      Object.defineProperty(window, name, {
        get: () => {
          throw new DOMException('막힘', 'SecurityError');
        },
      });
    }
  });
  await page.goto('/programs');
  await search(page, newWord());
  await expect(page.getByText('조건에 맞는 프로그램이 없어요. 조건을 바꿔 보세요.')).toBeVisible();
  await page.getByRole('main').getByRole('button', { name: '조건 초기화' }).last().click();
  await expect(page).toHaveURL('/programs');
});

test('스크립트가 늦게 와도 검색창에 친 검색어가 사라지지 않는다', async ({ page }) => {
  await page.route('**/_next/static/**/*.js*', async (route) => {
    await new Promise((resolve) => setTimeout(resolve, 1500));
    await route.continue();
  });
  await page.goto('/programs', { waitUntil: 'commit' });
  await expect(page.getByRole('searchbox')).toBeDisabled();
  const word = newWord();
  // 쓸 수 있게 될 때까지 기다렸다가 입력함
  await search(page, word);
  await expect(page).toHaveURL(`/programs?keyword=${encodeURIComponent(word)}`);
  await expect(page.getByRole('searchbox')).toHaveValue(word);
});
