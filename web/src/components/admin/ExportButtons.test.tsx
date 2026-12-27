import { act, cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import MembersPage from '@/app/admin/(console)/members/page';
import type { MyAccount } from '@/lib/admin/session';
import { renderInArea, stubDialog } from '@/lib/testing';

const login = vi.hoisted(() => ({ roles: [] as string[] }));
vi.mock('./AdminConsole', () => ({ useOperatorLogin: () => ({ stage: 'ACTIVE', account: { roles: login.roles } }) }));
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/admin/members',
  useSearchParams: () => new URLSearchParams('name=김&status=ACTIVE&page=2&size=20'),
}));

const MASKED = '가린 파일 내려받기';
const ORIGINAL = '원본 내려받기';
const PASSWORD = 'test-password';

let total: number;
let answer: () => Promise<Response>;
let sent: { path: string; body: unknown }[];

const file = async (headers: Record<string, string> = {}) =>
  new Response('엑셀', { headers: { 'Content-Disposition': "attachment; filename*=UTF-8''a.xlsx", ...headers } });
const json = (status: number, data: unknown, error: unknown = null) =>
  new Response(JSON.stringify({ success: !error, data, error }), { status });

beforeEach(() => {
  login.roles = ['SUPER_ADMIN'] satisfies MyAccount['roles'];
  total = 1;
  answer = file;
  sent = [];
  stubDialog();
  // jsdom에 없음
  URL.createObjectURL = () => 'blob:file';
  URL.revokeObjectURL = () => undefined;
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
  vi.stubGlobal('ResizeObserver', class { observe() {} disconnect() {} });
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    if (init.method !== 'POST') {
      return json(200, { items: [], page: 1, size: 20, totalElements: total, totalPages: 0 });
    }
    sent.push({ path, body: init.body ? JSON.parse(String(init.body)) : undefined });
    return answer();
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

const button = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name });
async function open() {
  renderInArea('admin', <MembersPage />);
  await screen.findByText(/건 · 이름 가나다순/);
}
async function askOriginal(reason: string) {
  fireEvent.click(button(ORIGINAL));
  const dialog = within(screen.getByRole('dialog', { name: ORIGINAL }));
  fireEvent.change(dialog.getByRole('textbox', { name: /내려받는 사유/ }), { target: { value: reason } });
  fireEvent.click(dialog.getByRole('button', { name: ORIGINAL }));
}

it('적용 중인 조건으로만 내려받고, 검색을 누르지 않은 값과 페이지는 보내지 않는다', async () => {
  await open();
  fireEvent.change(screen.getByLabelText('이메일'), { target: { value: 'gachi' } });
  fireEvent.click(button(MASKED));
  await waitFor(() => expect(sent).toHaveLength(1));
  const url = new URL(sent[0].path, 'http://localhost');
  expect(url.pathname).toBe('/api/admin/members/exports');
  expect(Object.fromEntries(url.searchParams)).toEqual({ name: '김', status: 'ACTIVE' });
});

it('결과가 0건이면 두 버튼을 막는다', async () => {
  total = 0;
  await open();
  expect(button(MASKED).disabled).toBe(true);
  expect(button(ORIGINAL).disabled).toBe(true);
});

it('만드는 동안 누른 버튼에 처리 중을 보이고 두 버튼을 막는다', async () => {
  let finish = () => undefined as void;
  answer = () => new Promise((resolve) => (finish = () => void file().then(resolve)));
  await open();
  fireEvent.click(button(MASKED));
  await waitFor(() => expect(button(MASKED).getAttribute('aria-busy')).toBe('true'));
  expect(button(MASKED).disabled).toBe(true);
  expect(button(ORIGINAL).disabled).toBe(true);
  expect(button(ORIGINAL).getAttribute('aria-busy')).toBeNull();
  await act(async () => finish());
  await waitFor(() => expect(button(MASKED).disabled).toBe(false));
});

it('상한을 넘으면 상한과 함께 조건을 좁히라고 안내한다', async () => {
  const error = { code: 'EXPORT_LIMIT_EXCEEDED', message: '', fieldErrors: null, details: { limit: 10000 }, traceId: '' };
  answer = async () => json(422, null, error);
  await open();
  fireEvent.click(button(MASKED));
  expect((await screen.findByRole('alert')).textContent).toContain(
    '한 번에 10,000건까지 내려받을 수 있습니다. 조건을 좁히십시오.',
  );
});

it('원본은 최고 관리자에게만 보인다', async () => {
  login.roles = ['OPERATIONS'];
  await open();
  expect(button(MASKED)).toBeTruthy();
  expect(screen.queryByRole('button', { name: ORIGINAL })).toBeNull();
});

it('원본은 사유를 받은 뒤 비밀번호를 한 번만 보이고, 닫으면 다시 볼 수 없다', async () => {
  answer = () => file({ 'X-File-Password': PASSWORD });
  await open();
  await askOriginal(' 정산 확인 ');
  const issued = await screen.findByRole('dialog', { name: '파일 비밀번호' });
  expect(within(issued).getByText(PASSWORD)).toBeTruthy();
  expect(sent[0].path).toMatch(/^\/api\/admin\/members\/original-exports\?/);
  expect(sent[0].body).toEqual({ reason: '정산 확인' });
  expect(window.location.href).not.toContain(PASSWORD);
  expect(JSON.stringify([{ ...sessionStorage }, { ...localStorage }])).not.toContain(PASSWORD);

  fireEvent.click(within(issued).getByRole('button', { name: '닫기' }));
  await waitFor(() => expect(screen.queryByText(PASSWORD)).toBeNull());
  // 다시 열면 지난 사유도 남지 않음
  fireEvent.click(button(ORIGINAL));
  expect(screen.getByRole<HTMLTextAreaElement>('textbox', { name: /내려받는 사유/ }).value).toBe('');
});

it('원본을 만들지 못하면 창을 닫고 알리며, 다시 열면 쓰던 사유가 남아 있다', async () => {
  answer = async () => json(500, null, { code: 'INTERNAL_ERROR', message: '서버 안내', fieldErrors: null, details: null, traceId: '' });
  await open();
  await askOriginal('정산 확인');
  await screen.findByRole('alert');
  expect(screen.queryByRole('dialog', { name: ORIGINAL })).toBeNull();
  fireEvent.click(button(ORIGINAL));
  expect(screen.getByRole<HTMLTextAreaElement>('textbox', { name: /내려받는 사유/ }).value).toBe('정산 확인');
});
