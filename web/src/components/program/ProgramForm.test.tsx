import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { ProgramForm } from './ProgramForm';
import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

type ProgramDetail = components['schemas']['ProgramDetail'];

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }), usePathname: () => '/' }));

const DRAFT: ProgramDetail = {
  id: 12,
  status: 'DRAFT',
  guestVisibility: null,
  operatorHiddenReason: null,
  title: '4주 도자기 정규반',
  intro: '컵과 접시를 만들어요.',
  category: { id: 1, name: '공예', hidden: false },
  images: [{ imageId: 31, url: '/31.png', width: 40, height: 40 }],
  roadAddress: '서울특별시 중구 세종대로 110',
  detailAddress: '2층',
  zipCode: '04524',
  sido: '서울특별시',
  sigungu: '중구',
  price: 180000,
  type: 'COURSE',
  level: 'BEGINNER',
  durationMinutes: 150,
  inclusions: null,
  materials: null,
  confirmMode: 'APPROVAL',
  maxPartySize: 4,
  bookingCloseHours: 3,
  hasSchedule: false,
  hasActiveBooking: false,
  version: 3,
};
const CATEGORIES = [
  { id: 1, name: '공예', icon: 'AMPHORA' as const },
  { id: 2, name: '요리', icon: 'CHEF_HAT' as const },
];

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const open = (changes: Partial<ProgramDetail> = {}, suspended = false) =>
  renderInHostCenter(
    <ProgramForm initial={{ ...DRAFT, ...changes }} categories={CATEGORIES} suspended={suspended} onCreated={vi.fn()} />,
  );
const button = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name });
const field = (name: RegExp) => screen.getByLabelText<HTMLInputElement>(name);

it('일정이 있으면 유형을 바꿀 수 없다', () => {
  open({ hasSchedule: true });
  expect(screen.getByRole<HTMLInputElement>('radio', { name: '단회형' }).disabled).toBe(true);
  expect(screen.getByRole<HTMLInputElement>('radio', { name: '과정형' }).checked).toBe(true);
  cleanup();
  open();
  expect(screen.getByRole<HTMLInputElement>('radio', { name: '단회형' }).disabled).toBe(false);
});

it('지금 카테고리가 고를 수 있는 목록에 없으면 숨김으로 보이고, 저장해도 그대로 보낸다', async () => {
  const category = { id: 9, name: '옛 공예', hidden: true };
  const sent = stubServer({ data: { ...DRAFT, category, version: 4 } });
  open({ category });
  const select = screen.getByLabelText<HTMLSelectElement>(/카테고리/);
  expect(select.selectedOptions[0].textContent).toBe('옛 공예 (숨김)');
  fireEvent.change(field(/^제목/), { target: { value: '새 제목' } });
  fireEvent.click(button('저장'));
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0]).toMatchObject({ method: 'PUT', body: { title: '새 제목', categoryId: 9, version: 3 } });
});

it('가격은 쉼표를 붙여 보이고 숫자로 저장한다', async () => {
  const sent = stubServer({ data: { ...DRAFT, price: 45000, version: 4 } });
  open();
  expect(field(/1인당 가격/).value).toBe('180,000');
  fireEvent.change(field(/1인당 가격/), { target: { value: '45000' } });
  expect(field(/1인당 가격/).value).toBe('45,000');
  fireEvent.click(button('저장'));
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0]).toMatchObject({ body: { price: 45000 } });
});

it.each([
  ['VISIBLE', '손님에게 보임'],
  ['CATEGORY_HIDDEN', '카테고리 숨김'],
  ['NO_UPCOMING_SCHEDULE', '예약 가능한 일정 없음'],
] as const)('공개 상태에서 %s이면 "%s"을 보인다', (guestVisibility, label) => {
  open({ status: 'PUBLIC', guestVisibility });
  expect(screen.getByText(label)).toBeTruthy();
  expect(button('비공개로 바꾸기')).toBeTruthy();
  expect(screen.queryByRole('button', { name: '공개하기' })).toBeNull();
});

it('고친 내용이 있으면 저장한 뒤 공개하고, 빠진 항목은 칸마다 보이고 첫 칸으로 간다', async () => {
  const sent = stubServer(
    { data: { ...DRAFT, title: '새 제목', intro: null, price: null, version: 4 } },
    {
      status: 400,
      error: {
        code: 'VALIDATION_FAILED',
        fieldErrors: [
          { field: 'price', message: '가격을 입력해 주세요.' },
          { field: 'intro', message: '소개를 입력해 주세요.' },
        ],
      },
    },
    { data: { ...DRAFT, status: 'PUBLIC', guestVisibility: 'NO_UPCOMING_SCHEDULE', version: 5 } },
  );
  open({ intro: null, price: null });
  fireEvent.change(field(/^제목/), { target: { value: '새 제목' } });
  fireEvent.click(button('공개하기'));

  expect(await screen.findByText('가격을 입력해 주세요.')).toBeTruthy();
  expect(screen.getByText('소개를 입력해 주세요.')).toBeTruthy();
  expect(document.activeElement).toBe(field(/^소개/));
  expect(sent.map(({ method, path }) => `${method} ${path}`)).toEqual([
    'PUT /api/host/programs/12',
    'POST /api/host/programs/12/publication',
  ]);
  expect(sent[1].body).toEqual({ version: 4 });

  // 저장은 되었으므로 고치지 않고 다시 누르면 공개만 한다
  await waitFor(() => expect(button('공개하기').disabled).toBe(false));
  fireEvent.click(button('공개하기'));
  expect((await screen.findByRole('link', { name: '일정 등록' })).getAttribute('href')).toBe(
    '/host/programs/12/schedules/new',
  );
  expect(sent).toHaveLength(3);
  expect(button('비공개로 바꾸기')).toBeTruthy();
});

it('운영자가 비공개했으면 사유를 보이고 공개할 수 없다', () => {
  open({ status: 'OPERATOR_HIDDEN', operatorHiddenReason: '다른 공방의 사진' });
  expect(button('공개하기').disabled).toBe(true);
  expect(screen.getByText(/다른 공방의 사진/)).toBeTruthy();
  expect(button('저장').disabled).toBe(false);
});

it('정지 중에는 공개할 수 없고 저장은 할 수 있다', () => {
  open({}, true);
  expect(button('공개하기').disabled).toBe(true);
  expect(button('저장').disabled).toBe(false);
});

it('주소를 확인하지 못하면 입력을 두고 알린다', async () => {
  stubServer({ status: 503, error: { code: 'TEMPORARY_ERROR', message: '잠시 뒤 다시 시도해 주세요.' } });
  open();
  fireEvent.change(field(/^상세 주소/), { target: { value: '3층 301호' } });
  fireEvent.click(button('저장'));
  expect(await screen.findByText('잠시 뒤 다시 시도해 주세요.')).toBeTruthy();
  expect(field(/^상세 주소/).value).toBe('3층 301호');
});

it('고치던 중에 비공개로 바꿔도 입력이 남고, 이어서 저장할 수 있다', async () => {
  const sent = stubServer(
    { data: { ...DRAFT, status: 'PRIVATE', version: 4 } },
    { data: { ...DRAFT, status: 'PRIVATE', title: '새 제목', version: 5 } },
  );
  open({ status: 'PUBLIC', guestVisibility: 'VISIBLE' });
  fireEvent.change(field(/^제목/), { target: { value: '새 제목' } });
  fireEvent.click(button('비공개로 바꾸기'));
  await waitFor(() => expect(button('공개하기')).toBeTruthy());
  expect(field(/^제목/).value).toBe('새 제목');
  fireEvent.click(button('저장'));
  await waitFor(() => expect(sent).toHaveLength(2));
  expect(sent[1].body).toMatchObject({ title: '새 제목', version: 4 });
});

it('비공개로 바꾸는 사이에 다른 곳에서 고친 내용이 있으면 덮어쓰지 않게 옛 버전으로 저장한다', async () => {
  const sent = stubServer(
    { data: { ...DRAFT, status: 'PRIVATE', title: '다른 창에서 고친 제목', version: 5 } },
    { status: 409, error: { code: 'CONFLICT_MODIFIED' } },
  );
  open({ status: 'PUBLIC', guestVisibility: 'VISIBLE' });
  fireEvent.change(field(/^제목/), { target: { value: '새 제목' } });
  fireEvent.click(button('비공개로 바꾸기'));
  await waitFor(() => expect(button('공개하기')).toBeTruthy());
  fireEvent.click(button('저장'));
  expect(await screen.findByText('다른 사용자가 먼저 수정했어요.')).toBeTruthy();
  expect(sent[1].body).toMatchObject({ version: 3 });
});

it('활성 예약이 있으면 장소와 소요 시간을 잠그고, 저장하면 그대로 보낸다', async () => {
  const sent = stubServer({ data: { ...DRAFT, hasActiveBooking: true, version: 4 } });
  open({ hasActiveBooking: true });
  expect(button('주소 검색').disabled).toBe(true);
  expect(field(/^상세 주소/).disabled).toBe(true);
  expect(field(/^소요 시간/).disabled).toBe(true);
  fireEvent.change(field(/^제목/), { target: { value: '새 제목' } });
  fireEvent.click(button('저장'));
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0].body).toMatchObject({
    title: '새 제목',
    roadAddress: '서울특별시 중구 세종대로 110',
    detailAddress: '2층',
    durationMinutes: 150,
  });
});

it('제목의 글자 수를 앞뒤 공백을 빼고 보인다', () => {
  open({ title: '도자기' });
  expect(screen.getByText('3 / 60자')).toBeTruthy();
  fireEvent.change(field(/^제목/), { target: { value: ' 도자기 반 ' } });
  expect(screen.getByText('5 / 60자')).toBeTruthy();
});
