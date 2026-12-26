import { cleanup, configure, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { AreaProviders } from '@/components/layout/AreaProviders';

import Page from './page';

const API = '/api/me/host-application';

const router = vi.hoisted(() => ({ replace: vi.fn(), push: vi.fn(), back: vi.fn() }));
vi.mock('next/navigation', () => ({
  useRouter: () => router,
  usePathname: () => '/me/host-application',
  useSearchParams: () => new URLSearchParams(),
}));

// 느린 PC에서도 첫 조회를 기다리게 기본 1초보다 길게 둠
configure({ asyncUtilTimeout: 4000 });

const CONTENT = {
  kind: 'BUSINESS',
  activityName: '흙과손',
  intro: '마포의 도자기 공방이에요.',
  phone: '0212345678',
  businessName: '흙과손 공방',
  businessNumber: '1234567890',
};
const EMPTY = { state: 'NONE', content: null, requestedAt: null, rejectReason: null };
const PENDING = { ...EMPTY, state: 'PENDING', content: CONTENT, requestedAt: '2026-12-20T01:12:00Z' };
const REJECTED = { ...PENDING, state: 'REJECTED', rejectReason: '소개를 더 적어 주세요.' };

const response = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });
const ok = (data: unknown) => response(200, { success: true, data, error: null });
const fail = (status: number, code: string, message: string) =>
  response(status, { success: false, data: null, error: { code, message, fieldErrors: null, details: null, traceId: '' } });

let application: unknown;
let onApply: () => Response;
let sent: Record<string, unknown>[];

beforeEach(() => {
  // jsdom에는 창을 여닫는 기능이 없음
  HTMLDialogElement.prototype.showModal ??= vi.fn();
  HTMLDialogElement.prototype.close ??= vi.fn();
  application = EMPTY;
  sent = [];
  onApply = () => ok((application = PENDING));
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init: RequestInit) => {
      if (path === '/api/me') {
        return ok({ id: 1, email: 'gachi@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 });
      }
      if (path === API && init.method === 'POST') {
        sent.push(JSON.parse(init.body as string));
        return onApply();
      }
      return ok(application);
    }),
  );
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function open(state: unknown) {
  application = state;
  render(
    <AreaProviders area="customer">
      <Page />
    </AreaProviders>,
  );
}

const field = (label: string) => screen.getByLabelText<HTMLInputElement>(new RegExp(`^${label}`));
const type = (label: string, value: string) => fireEvent.change(field(label), { target: { value } });
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));

async function fillIndividual() {
  open(EMPTY);
  await screen.findByRole('button', { name: '신청하기' });
  type('활동명', '흙과손');
  type('소개', '마포의 도자기 공방이에요.');
  type('연락처', '02-1234-5678');
}

it('미신청이면 빈 양식을 보이고, 사업자를 고를 때만 상호와 사업자등록번호를 받는다', async () => {
  await fillIndividual();
  expect(screen.getByText(/예약이 확정된 손님에게 보여요/)).toBeTruthy();
  expect(screen.queryByLabelText(/^상호/)).toBeNull();

  fireEvent.click(screen.getByRole('radio', { name: '사업자' }));
  click('신청하기');
  await screen.findByText('상호를 입력해 주세요.');
  await screen.findByText(/사업자등록번호 10자리/);
  expect(sent).toEqual([]);

  type('상호', '흙과손 공방');
  type('사업자등록번호', '123-45-67890');
  click('신청하기');
  await screen.findByRole('heading', { name: '심사 중이에요' });
  expect(sent).toEqual([{ ...CONTENT, phone: '02-1234-5678' }]);
});

it('개인으로 되돌리면 적어 둔 사업자 정보를 보내지 않는다', async () => {
  await fillIndividual();
  fireEvent.click(screen.getByRole('radio', { name: '사업자' }));
  type('상호', '흙과손 공방');
  fireEvent.click(screen.getByRole('radio', { name: '개인' }));
  expect(screen.queryByLabelText(/^상호/)).toBeNull();
  click('신청하기');
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0]).toMatchObject({ kind: 'INDIVIDUAL', businessName: null, businessNumber: null });
});

it('심사 중이면 신청일과 신청 내용을 보이고 양식은 없다', async () => {
  open(PENDING);
  await screen.findByRole('heading', { name: '심사 중이에요' });
  expect(screen.getByText(/2026년 12월 20일|12월 20일/)).toBeTruthy();
  for (const text of ['사업자', '흙과손', '마포의 도자기 공방이에요.', '02-1234-5678', '흙과손 공방', '123-45-67890']) {
    expect(screen.getByText(text)).toBeTruthy();
  }
  expect(screen.queryByRole('textbox')).toBeNull();
});

it('반려이면 사유와 이전 내용이 채워진 양식으로 다시 신청한다', async () => {
  open(REJECTED);
  await screen.findByText(/소개를 더 적어 주세요\./);
  expect(field('활동명').value).toBe('흙과손');
  expect(field('연락처').value).toBe('02-1234-5678');
  expect(field('사업자등록번호').value).toBe('123-45-67890');
  expect(screen.getByRole<HTMLInputElement>('radio', { name: '사업자' }).checked).toBe(true);
  click('다시 신청하기');
  await screen.findByRole('heading', { name: '심사 중이에요' });
});

it('그만뒀으면 보관한 프로필이 채워진 양식을 보인다', async () => {
  open({ ...EMPTY, state: 'RESIGNED', content: CONTENT });
  await screen.findByText(/호스트를 그만뒀어요/);
  expect(field('소개').value).toBe(CONTENT.intro);
  expect(screen.getByRole('button', { name: '다시 신청하기' })).toBeTruthy();
});

it.each([
  ['APPROVED', '입점이 승인됐어요'],
  ['SUSPENDED', '활동이 정지됐어요'],
])('%s이면 안내와 호스트 센터로 가는 수단만 보인다', async (state, title) => {
  open({ ...EMPTY, state });
  await screen.findByRole('heading', { name: title });
  expect(screen.getByRole('link', { name: '호스트 센터로 가기' }).getAttribute('href')).toBe('/host');
  expect(screen.queryByRole('textbox')).toBeNull();
});

it('이미 쓰는 활동명이면 활동명 칸 아래에 알리고 입력을 남긴다', async () => {
  onApply = () => fail(422, 'HOST_NAME_TAKEN', '이미 쓰고 있는 활동명이에요.');
  await fillIndividual();
  click('신청하기');
  await screen.findByText('이미 쓰고 있는 활동명이에요.');
  expect(field('활동명').getAttribute('aria-invalid')).toBe('true');
  expect(field('소개').value).toBe('마포의 도자기 공방이에요.');
});

it('다른 곳에서 이미 신청했으면 상태를 다시 읽어 그 모습으로 바꾼다', async () => {
  onApply = () => {
    application = PENDING;
    return fail(409, 'ALREADY_PROCESSED', '이미 처리됐어요.');
  };
  await fillIndividual();
  click('신청하기');
  await screen.findByRole('heading', { name: '심사 중이에요' });
  expect(screen.queryByRole('textbox')).toBeNull();
});
