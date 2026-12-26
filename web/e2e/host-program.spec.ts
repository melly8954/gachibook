import { expect, test, type Browser, type Page } from '@playwright/test';

import { apply, approve, newActivityName, openAdmin } from './hosts';
import { button, pngFile, signUp } from './members';

/** 승인된 새 호스트로 프로그램 목록을 연다 */
async function openPrograms(page: Page, browser: Browser) {
  const activityName = newActivityName();
  await signUp(page);
  await apply(page, activityName);
  const admin = await openAdmin(browser);
  await approve(admin, activityName);
  await admin.context().close();
  await page.goto('/host');
  await page.getByRole('link', { name: '프로그램', exact: true }).click();
  await expect(page).toHaveURL('/host/programs');
}

const field = (page: Page, name: string) => page.getByRole('textbox', { name: new RegExp(`^${name}`) });
const choose = (page: Page, name: string) => page.getByText(name, { exact: true }).click();

/** 제목만 넣어 저장한다 */
async function createDraft(page: Page, title: string) {
  await page.getByRole('link', { name: '프로그램 등록' }).first().click();
  // 목록에도 제목 칸이 있어 등록 화면이 열린 뒤에 채움
  await expect(page.getByRole('heading', { name: '프로그램 등록' })).toBeVisible();
  await field(page, '제목').fill(title);
  await button(page, '저장').click();
  await expect(page).toHaveURL(/\/host\/programs\/\d+$/);
  await expect(page.getByRole('heading', { name: title, level: 1 })).toBeVisible();
}

async function pickAddress(page: Page) {
  await button(page, '주소 검색').click();
  const dialog = page.getByRole('dialog', { name: '주소 검색' });
  await dialog.getByRole('textbox').fill('세종대로 110');
  await dialog.getByRole('textbox').press('Enter');
  await dialog.getByRole('button', { name: /서울특별시 중구 세종대로 110/ }).click();
  await expect(field(page, '주소')).toHaveValue('서울특별시 중구 세종대로 110');
  await expect(field(page, '상세 주소')).toBeFocused();
}

/** KST로 오늘부터 며칠 뒤의 날짜 */
const dayAfter = (days: number) => new Date(Date.now() + (9 + days * 24) * 3_600_000).toISOString().slice(0, 10);

const row = (page: Page, text: string) => page.getByRole('row').filter({ hasText: text });

test('등록한 프로그램의 빠진 항목을 채워 공개하고, 과정형 일정을 등록하면 손님에게 보인다', async ({ page, browser }) => {
  test.setTimeout(120_000);
  await openPrograms(page, browser);
  await createDraft(page, '4주 도자기 정규반');
  // 처음 저장한 뒤의 뒤로 가기는 다 쓴 양식이 아니라 목록으로 간다
  await page.goBack();
  await expect(page).toHaveURL('/host/programs');
  await page.getByRole('link', { name: '4주 도자기 정규반' }).click();

  await button(page, '공개하기').click();
  for (const message of ['소개를 입력해 주세요.', '카테고리를 골라 주세요.', '주소를 검색해 골라 주세요.', '사진을 한 장 이상 올려 주세요.', '가격을 입력해 주세요.', '난이도를 골라 주세요.', '소요 시간을 입력해 주세요.', '확정 방식을 골라 주세요.']) {
    await expect(page.getByText(message)).toBeVisible();
  }
  await expect(page.getByRole('combobox', { name: '카테고리' })).toBeFocused();

  await page.getByRole('combobox', { name: '카테고리' }).selectOption({ index: 1 });
  await choose(page, '과정형');
  await field(page, '소개').fill('컵과 접시를 차례로 만들어요.');
  await page.getByLabel('사진 추가').setInputFiles([await pngFile(page, '하나.png'), await pngFile(page, '둘.png')]);
  await expect(page.getByRole('img', { name: '올린 사진' })).toHaveCount(2);
  await pickAddress(page);
  await field(page, '상세 주소').fill('2층');
  await field(page, '1인당 가격').fill('0');
  await choose(page, '호스트 승인');
  await choose(page, '초급');
  await field(page, '소요 시간').fill('150');
  await button(page, '공개하기').click();
  await expect(page.getByText('프로그램을 공개했어요.')).toBeVisible();
  await expect(page.getByText('예약 가능한 일정 없음')).toBeVisible();

  await page.getByRole('link', { name: '일정 등록' }).click();
  await expect(page.getByRole('heading', { name: '일정 등록' })).toBeVisible();
  await expect(page.getByLabel(/날짜$/)).toHaveCount(2);
  await page.getByLabel('1회차 날짜').fill(dayAfter(7));
  await page.getByLabel('1회차 시작 시각').fill('19:00');
  await expect(page.getByText('21:30에 끝나요')).toBeVisible();
  await page.getByLabel('2회차 날짜').fill(dayAfter(7));
  await page.getByLabel('2회차 시작 시각').fill('20:00');
  await field(page, '정원').fill('10');
  await button(page, '등록').click();
  await expect(page.getByText('앞 회차가 끝난 뒤의 일시를 입력해 주세요.')).toBeVisible();
  await page.getByLabel('2회차 날짜').fill(dayAfter(14));
  await button(page, '등록').click();
  await expect(page).toHaveURL(/\/schedules$/);
  await expect(row(page, `${dayAfter(7)} 19:00`)).toContainText('2회차');

  await page.getByRole('link', { name: '프로그램', exact: true }).click();
  await expect(row(page, '4주 도자기 정규반')).toContainText('1개');
  await expect(row(page, '4주 도자기 정규반')).toContainText('무료');
  await page.getByRole('link', { name: '4주 도자기 정규반' }).click();
  await expect(page.getByText('손님에게 보임')).toBeVisible();
  await expect(page.getByRole('radio', { name: '단회형' })).toBeDisabled();
});

test('일정을 복사하고, 정원을 바꾸고, 사유를 적어 취소하고, 탭으로 나눠 본다', async ({ page, browser }) => {
  test.setTimeout(120_000);
  await openPrograms(page, browser);
  await createDraft(page, '원데이 클래스');
  await page.getByRole('link', { name: '일정 관리' }).click();
  // 유형과 소요 시간이 있어야 일정을 등록할 수 있다
  await page.getByRole('link', { name: '유형과 소요 시간 입력' }).click();
  await choose(page, '단회형');
  await field(page, '소요 시간').fill('90');
  await button(page, '저장').click();
  await expect(page.getByText('프로그램을 저장했어요.').last()).toBeVisible();

  await page.getByRole('link', { name: '일정 관리' }).click();
  await page.getByRole('link', { name: '일정 등록' }).first().click();
  await page.getByLabel('1회차 날짜').fill(dayAfter(3));
  await page.getByLabel('1회차 시작 시각').fill('14:00');
  await field(page, '정원').fill('8');
  await button(page, '등록').click();
  const first = row(page, `${dayAfter(3)} 14:00`);
  await expect(first).toContainText('8명');

  await first.getByRole('link', { name: '복사' }).click();
  await expect(page.getByLabel('1회차 시작 시각')).toHaveValue('14:00');
  await expect(page.getByLabel('1회차 날짜')).toHaveValue('');
  await expect(field(page, '정원')).toHaveValue('8');
  await page.getByLabel('1회차 날짜').fill(dayAfter(5));
  await button(page, '등록').click();
  await expect(row(page, `${dayAfter(5)} 14:00`)).toBeVisible();

  await first.getByRole('button', { name: '정원 변경' }).click();
  const capacity = page.getByRole('dialog', { name: '정원 변경' });
  await capacity.getByRole('textbox', { name: '정원' }).fill('12');
  await capacity.getByRole('button', { name: '정원 변경' }).click();
  await expect(first).toContainText('12명');

  await first.getByRole('button', { name: '일정 취소' }).click();
  const cancel = page.getByRole('dialog', { name: '일정을 취소할까요?' });
  await cancel.getByRole('button', { name: '일정 취소' }).click();
  await expect(cancel.getByText('취소 사유는 1~500자로 입력해 주세요.')).toBeVisible();
  await cancel.getByRole('textbox', { name: '취소 사유' }).fill('공방 공사');
  await cancel.getByRole('button', { name: '일정 취소' }).click();
  await expect(first).toHaveCount(0);

  await button(page, '취소').click();
  await expect(page).toHaveURL(/\?tab=CANCELLED$/);
  await expect(first).toContainText('취소');
  await expect(first.getByRole('button', { name: '정원 변경' })).toHaveCount(0);
  await page.reload();
  await expect(first).toBeVisible();
  await button(page, '지난').click();
  await expect(page.getByText('지난 일정이 없어요.')).toBeVisible();
});

test('프로그램을 복제하고 삭제하며, 삭제할 수 없으면 먼저 할 일을 알린다', async ({ page, browser }) => {
  test.setTimeout(120_000);
  await openPrograms(page, browser);
  await createDraft(page, '원본 프로그램');
  await choose(page, '단회형');
  await field(page, '소요 시간').fill('60');
  await button(page, '저장').click();
  await expect(page.getByText('프로그램을 저장했어요.').last()).toBeVisible();
  await page.getByRole('link', { name: '일정 관리' }).click();
  await page.getByRole('link', { name: '일정 등록' }).first().click();
  await page.getByLabel('1회차 날짜').fill(dayAfter(3));
  await page.getByLabel('1회차 시작 시각').fill('10:00');
  await field(page, '정원').fill('4');
  await button(page, '등록').click();
  await expect(row(page, `${dayAfter(3)} 10:00`)).toBeVisible();

  await page.getByRole('link', { name: '프로그램', exact: true }).click();
  const dialog = page.getByRole('dialog', { name: '프로그램을 삭제할까요?' });
  await row(page, '원본 프로그램').getByRole('button', { name: '삭제' }).click();
  await dialog.getByRole('button', { name: '프로그램 삭제' }).click();
  await expect(page.getByText('일정이 남아 있어 삭제할 수 없어요. 일정을 먼저 삭제해 주세요.')).toBeVisible();
  // 실패 안내는 닫을 때까지 남아 화면 오른쪽 위의 버튼을 가린다
  await page.getByRole('alert').getByRole('button', { name: '닫기' }).click();

  await row(page, '원본 프로그램').getByRole('button', { name: '복제' }).click();
  await expect(page).toHaveURL(/\/host\/programs\/\d+$/);
  await expect(field(page, '소요 시간')).toHaveValue('60');
  await field(page, '제목').fill('복제한 프로그램');
  await button(page, '저장').click();
  await expect(page.getByRole('heading', { name: '복제한 프로그램', level: 1 })).toBeVisible();

  await page.getByRole('link', { name: '프로그램', exact: true }).click();
  await row(page, '복제한 프로그램').getByRole('button', { name: '삭제' }).click();
  await dialog.getByRole('button', { name: '프로그램 삭제' }).click();
  await expect(page.getByText('프로그램을 삭제했어요.')).toBeVisible();
  await expect(row(page, '복제한 프로그램')).toHaveCount(0);
  await expect(row(page, '원본 프로그램')).toBeVisible();
});
