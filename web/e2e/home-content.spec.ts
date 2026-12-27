import { randomUUID } from 'node:crypto';

import { expect, test } from '@playwright/test';

import { openAdmin } from './hosts';
import { button, pngFile } from './members';
import { choose, dayAfter, field, hideProgram, openPrograms, publishProgram, row } from './programs';

const unique = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

test('콘텐츠 담당이 배너, 추천, 공지를 등록하면 손님 홈과 호스트 센터에 보이고, 프로그램을 비공개하면 추천에서 빠진다', async ({ page, browser }) => {
  test.setTimeout(180_000);
  const program = unique('도자기');
  const notice = unique('연휴 안내');
  const banner = unique('겨울 공예 모음');
  await openPrograms(page, browser);
  const programId = await publishProgram(page, { title: program, level: '입문', price: 45_000, startDate: dayAfter(5) });

  const admin = await openAdmin(browser);
  await admin.goto('/admin/notices/new');
  await field(admin, '제목').fill(notice);
  await admin.getByRole('textbox', { name: '본문' }).fill('연휴에는 쉽니다.');
  await choose(admin, '지금 게시');
  await button(admin, '저장').click();
  await expect(admin).toHaveURL(/\/admin\/notices\/\d+$/);

  await admin.getByRole('link', { name: '배너', exact: true }).click();
  await admin.getByRole('link', { name: '배너 등록' }).first().click();
  await expect(admin.getByRole('heading', { name: '배너 등록' })).toBeVisible();
  await admin.getByLabel('사진 추가').setInputFiles([await pngFile(admin, '배너.png')]);
  await expect(admin.getByRole('img', { name: '손님 화면에 보일 모양' })).toBeVisible();
  await field(admin, '이미지 설명 문구').fill(banner);
  await admin.getByRole('combobox', { name: '연결 대상' }).selectOption({ label: '프로그램' });
  await admin.getByRole('searchbox', { name: '프로그램 검색' }).fill(program);
  await button(admin, '검색').click();
  await admin.getByRole('button', { name: program }).click();
  await admin.getByLabel('노출 시작').fill(`${dayAfter(-1)}T00:00`);
  await admin.getByLabel('노출 끝').fill(`${dayAfter(1)}T00:00`);
  await button(admin, '저장').click();
  await expect(admin).toHaveURL(/\/admin\/banners\/\d+$/);
  await expect(admin.getByText('노출 중')).toBeVisible();

  await admin.getByRole('link', { name: '추천 프로그램' }).click();
  await button(admin, '프로그램 추가').first().click();
  await admin.getByRole('searchbox', { name: '프로그램 검색' }).fill(program);
  await button(admin, '검색').click();
  await admin.getByRole('button', { name: program }).click();
  await admin.getByLabel('노출 시작').fill(`${dayAfter(-1)}T00:00`);
  await admin.getByLabel('노출 끝').fill(`${dayAfter(1)}T00:00`);
  await button(admin, '저장').click();
  await expect(row(admin, program)).toContainText('노출 중');

  const guest = await (await browser.newContext()).newPage();
  await guest.goto('/');
  const recommended = guest.getByRole('region', { name: '추천 프로그램' });
  await expect(recommended.getByRole('heading', { name: program })).toBeVisible();
  // 다른 배너가 없어 저절로 넘어가지 않는다
  await guest.getByRole('link', { name: banner }).click();
  await expect(guest).toHaveURL(`/programs/${programId}`);
  await guest.goto('/notices');
  await expect(guest.getByRole('link', { name: notice })).toBeVisible();
  await page.goto('/host/notices');
  await expect(page.getByText(notice)).toBeVisible();

  await page.goto('/host/programs');
  await hideProgram(page, program);
  await guest.goto('/');
  await expect(guest.getByRole('heading', { name: '곧 열리는 프로그램' })).toBeVisible();
  await expect(guest.getByRole('heading', { name: program })).toHaveCount(0);
  await expect(guest.getByRole('link', { name: banner })).toHaveCount(0);
  await admin.reload();
  await expect(row(admin, program)).toContainText('비공개');
  await guest.context().close();
  await admin.context().close();
});
