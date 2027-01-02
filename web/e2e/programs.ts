import { expect, type Browser, type Page } from '@playwright/test';

import { apply, approve, newActivityName, openAdmin } from './hosts';
import { button, pngFile, signUp } from './members';

/** 승인된 새 호스트로 프로그램 목록을 연다 */
export async function openPrograms(page: Page, browser: Browser) {
  const activityName = newActivityName();
  await signUp(page);
  await apply(page, activityName);
  const admin = await openAdmin(browser);
  await approve(admin, activityName);
  await admin.context().close();
  await page.goto('/host');
  await openProgramList(page);
}

export const field = (page: Page, name: string) => page.getByRole('textbox', { name: new RegExp(`^${name}`) });
export const choose = (page: Page, name: string) => page.getByText(name, { exact: true }).click();

/** 제목만 넣어 저장한다 */
export async function createDraft(page: Page, title: string) {
  await page.getByRole('link', { name: '프로그램 등록' }).first().click();
  // 목록에도 제목 칸이 있어 등록 화면이 열린 뒤에 채움
  await expect(page.getByRole('heading', { name: '프로그램 등록' })).toBeVisible();
  await field(page, '제목').fill(title);
  await button(page, '저장').click();
  await expect(page).toHaveURL(/\/host\/programs\/\d+$/);
  await expect(page.getByRole('heading', { name: title, level: 1 })).toBeVisible();
}

/** 주소 검색에서 서울특별시 중구의 주소를 고른다 */
export async function pickAddress(page: Page) {
  await button(page, '주소 검색').click();
  const dialog = page.getByRole('dialog', { name: '주소 검색' });
  await dialog.getByRole('textbox').fill('세종대로 110');
  await dialog.getByRole('textbox').press('Enter');
  await dialog.getByRole('button', { name: /서울특별시 중구 세종대로 110/ }).click();
  await expect(field(page, '주소')).toHaveValue('서울특별시 중구 세종대로 110');
  await expect(field(page, '상세 주소')).toBeFocused();
}

/** KST로 오늘부터 며칠 뒤의 날짜 */
export const dayAfter = (days: number) => new Date(Date.now() + (9 + days * 24) * 3_600_000).toISOString().slice(0, 10);

/** 호스트 센터의 메뉴로 프로그램 목록을 연다. 하위 화면은 제목 위에도 같은 이름의 링크가 있다 */
export async function openProgramList(page: Page) {
  const menu = page.getByRole('navigation', { name: /메뉴/ });
  await menu.getByRole('link', { name: '프로그램 관리', exact: true }).click();
  await expect(page).toHaveURL('/host/programs');
}

export const row = (page: Page, text: string) => page.getByRole('row').filter({ hasText: text });

type NewProgram = { title: string; level: string; price: number; startDate: string };

/** 단회형 프로그램을 공개하고 14시에 시작하는 일정 하나를 등록해 번호를 돌려준다. 프로그램 목록에서 시작하고 끝난다 */
export async function publishProgram(page: Page, { title, level, price, startDate }: NewProgram) {
  await createDraft(page, title);
  const id = new URL(page.url()).pathname.split('/').at(-1)!;
  await page.getByRole('combobox', { name: '카테고리' }).selectOption({ index: 1 });
  await choose(page, '단회형');
  await field(page, '소개').fill('컵과 접시를 만들어요.');
  await page.getByLabel('사진 추가').setInputFiles([await pngFile(page, '하나.png')]);
  await expect(page.getByRole('img', { name: '올린 사진' })).toHaveCount(1);
  await pickAddress(page);
  await field(page, '1인당 가격').fill(String(price));
  await choose(page, '호스트 승인');
  await choose(page, level);
  await field(page, '소요 시간').fill('90');
  await button(page, '공개하기').click();
  await expect(page.getByText('프로그램을 공개했어요.')).toBeVisible();

  await page.getByRole('link', { name: '일정 등록' }).click();
  await page.getByLabel('1회차 날짜').fill(startDate);
  await page.getByLabel('1회차 시작 시각').fill('14:00');
  await field(page, '정원').fill('10');
  await button(page, '등록').click();
  await expect(row(page, `${startDate} 14:00`)).toBeVisible();
  await openProgramList(page);
  return id;
}

/** 호스트 센터의 메뉴로 예약 목록을 연다 */
export async function openBookingList(page: Page) {
  await page.getByRole('navigation', { name: /메뉴/ }).getByRole('link', { name: '예약 관리' }).click();
  // 프로그램 목록에도 같은 제목의 행이 있어 화면이 바뀌기를 기다림
  await expect(page.getByRole('heading', { name: '예약 관리', level: 1 })).toBeVisible();
}

/** 공개한 프로그램을 비공개로 바꾼다. 프로그램 목록에서 시작한다 */
export async function hideProgram(page: Page, title: string) {
  await page.getByRole('link', { name: title }).click();
  await button(page, '비공개로 바꾸기').click();
  await expect(page.getByText('프로그램을 비공개로 바꿨어요.')).toBeVisible();
}
