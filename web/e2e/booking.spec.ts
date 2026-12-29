import { randomUUID } from 'node:crypto';

import { expect, test, type Browser, type Page } from '@playwright/test';

import { button, logIn, PASSWORD, signUp } from './members';
import { dayAfter, openPrograms, publishProgram, row } from './programs';

const newTitle = () => `도자기${randomUUID().slice(0, 8)}`;
const openGuest = async (browser: Browser) => (await browser.newContext()).newPage();

/** C-03에서 일정을 골라 신청 화면을 연다 */
async function chooseSchedule(guest: Page, programId: string) {
  await guest.goto(`/programs/${programId}`);
  await guest.getByText('10자리 남음').click();
  await guest.getByRole('link', { name: '예약하기' }).click();
}

/** 신청하고 결과에서 내 예약 상세를 연다 */
async function request(guest: Page, people: number) {
  await button(guest, `${people}명 예약 신청`).click();
  await expect(guest.getByText('확정을 기다려요')).toBeVisible();
  await guest.getByRole('link', { name: '예약 보기' }).click();
  await expect(guest.getByRole('heading', { name: '예약 상세' })).toBeVisible();
}

test('일정을 고르고 로그인해 신청한 예약을 호스트가 확정하면 손님에게 호스트 연락처가 보인다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const title = newTitle();
  await openPrograms(page, browser);
  const programId = await publishProgram(page, { title, level: '입문', price: 45_000, startDate: dayAfter(5) });

  const signedUp = await openGuest(browser);
  const email = await signUp(signedUp);
  await signedUp.context().close();
  const guest = await openGuest(browser);
  await chooseSchedule(guest, programId);
  // 로그인하면 고른 일정으로 돌아온다 (001 FR-009)
  await expect(guest).toHaveURL(/\/login\?/);
  await logIn(guest, email, PASSWORD);
  await expect(guest).toHaveURL(new RegExp(`/programs/${programId}/book\\?scheduleId=\\d+`));
  await request(guest, 1);
  await expect(guest.getByText('02-123-4567')).toBeHidden();
  await guest.goto('/bookings');
  await expect(guest.getByText(title)).toBeVisible();

  // 처리 대기가 있어 신청됨만 걸러 열린다
  await page.getByRole('link', { name: /^예약/ }).click();
  await expect(page.getByRole('link', { name: /^예약 처리 대기 1 ?건$/ })).toBeVisible();
  await expect(page.getByRole('button', { name: '상태: 확정 대기 해제' })).toBeVisible();
  await expect(row(page, title)).toContainText('김가치');
  await row(page, title).getByRole('checkbox').check();
  await button(page, '선택한 1건 확정').click();
  await expect(page.getByText('1건을 확정했어요.')).toBeVisible();
  await expect(row(page, title)).toBeHidden();
  await expect(page.getByRole('link', { name: '예약', exact: true })).toBeVisible();

  // 새 알림의 안내에도 같은 제목의 링크가 있어 본문에서 고름
  await guest.getByRole('main').getByRole('link', { name: title }).click();
  await expect(guest.getByText('예약됐어요')).toBeVisible();
  // 휴대폰 폭의 전화 링크와 넓은 화면의 글자 중 보이는 것
  await expect(guest.getByText('02-123-4567').filter({ visible: true })).toBeVisible();
  await guest.context().close();
});

test('손님이 인원을 줄이고 사유를 골라 취소하면 호스트 상세에 처음 인원과 사유가 보인다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const title = newTitle();
  await openPrograms(page, browser);
  const programId = await publishProgram(page, { title, level: '입문', price: 45_000, startDate: dayAfter(5) });

  const guest = await openGuest(browser);
  await signUp(guest);
  await chooseSchedule(guest, programId);
  // 프로그램 상세에도 같은 버튼이 있어 신청 화면이 열린 뒤에 누름
  await expect(guest).toHaveURL(/\/book\?/);
  await button(guest, '한 명 더하기').click();
  await button(guest, '한 명 더하기').click();
  await expect(guest.getByText('135,000원')).toBeVisible();
  await request(guest, 3);
  await button(guest, '인원 줄이기').click();
  const reduce = guest.getByRole('dialog', { name: '인원 줄이기' });
  await reduce.getByRole('button', { name: '인원 줄이기' }).click();
  await expect(guest.getByText('인원을 2명으로 줄였어요.')).toBeVisible();
  await button(guest, '예약 취소').click();
  const cancel = guest.getByRole('dialog', { name: '예약을 취소할까요?' });
  await cancel.getByRole('combobox').selectOption({ label: '개인 사정' });
  await cancel.getByRole('button', { name: '예약 취소' }).click();
  await expect(guest.getByText('예약을 취소했어요.')).toBeVisible();
  await guest.context().close();

  // 처리 대기가 없으므로 전체로 열린다
  await page.getByRole('link', { name: /^예약/ }).click();
  // 프로그램 목록에도 같은 제목의 행이 있어 화면이 바뀐 뒤에 고름
  await expect(page.getByRole('heading', { name: '예약', level: 1 })).toBeVisible();
  await row(page, title).getByRole('link').click();
  await expect(page.getByRole('heading', { name: /^예약 B-/ })).toBeVisible();
  await expect(page.getByText('손님 취소')).toBeVisible();
  await expect(page.getByText('2명 (처음 3명)')).toBeVisible();
  await expect(page.getByText('개인 사정')).toBeVisible();
});
