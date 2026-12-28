import { act, cleanup, configure, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog } from '@/lib/testing';

import Page from './page';

const PATH = '/admin/audit-logs';
const ERASED = '탈퇴한 회원의 정보라 지웠습니다.';

vi.mock('next/navigation', async () => {
  const { useSyncExternalStore } = await import('react');
  const subscribe = (onChange: () => void) => {
    window.addEventListener('test:url', onChange);
    return () => window.removeEventListener('test:url', onChange);
  };
  return {
    useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
    usePathname: () => '/admin/audit-logs',
    useSearchParams: () => new URLSearchParams(useSyncExternalStore(subscribe, () => window.location.search)),
  };
});

type Reply = { status?: number; data?: unknown; error?: Record<string, unknown> };
let replies: Record<string, Reply | (() => Reply)>;
let sent: { method: string; path: string; body: unknown }[];

const HOST = { memberId: 131, name: '한도예', activityName: '흙과손' };
const GONE = { memberId: 117, name: null, activityName: null };
const action = (id: number, extra: Record<string, unknown> = {}) => ({
  id,
  createdAt: '2026-12-19T05:10:00Z',
  operatorId: 1,
  operatorName: '박운영',
  operatorEmail: 'ops@gachibook.example',
  action: 'PROGRAM_HIDDEN',
  targetType: 'PROGRAM',
  targetId: 7,
  targetName: '4주 도자기 정규반',
  member: null,
  reason: '사진이 다름',
  erased: false,
  clientAddress: '203.0.113.7',
  ...extra,
});
const access = (id: number, extra: Record<string, unknown> = {}) => ({
  id,
  createdAt: '2026-12-19T05:10:00Z',
  kind: 'DETAIL',
  actorType: 'OPERATOR',
  operatorId: 1,
  operatorName: '박운영',
  operatorEmail: 'ops@gachibook.example',
  loginEmail: null,
  host: null,
  screen: 'A-09',
  subjects: [],
  conditions: [],
  resultCount: null,
  original: null,
  reason: null,
  clientAddress: '203.0.113.7',
  ...extra,
});
const page = (...items: unknown[]): Reply => ({
  data: { items, page: 1, size: 10, totalElements: items.length, totalPages: 1 },
});
const month = (value: string, checked: Record<string, unknown> = {}) => ({
  month: value,
  checkedAt: null,
  checkedBy: null,
  memo: null,
  ...checked,
});

// 느린 PC에서도 첫 조회를 기다리게 기본 1초보다 길게 둠
configure({ asyncUtilTimeout: 4000 });

beforeEach(() => {
  // 한국 시각으로 12월 22일 0시 30분
  vi.useFakeTimers({ toFake: ['Date'], now: new Date('2026-12-21T15:30:00Z') });
  replies = {
    '/api/admin/audit-logs': page(action(1)),
    '/api/admin/audit-logs/filter-options': {
      data: { operators: [{ id: 1, name: '박운영', email: 'ops@gachibook.example', active: false }] },
    },
    '/api/admin/access-logs': page(access(1)),
    '/api/admin/purge-logs': page(),
    '/api/admin/audit-checks': { data: { months: [] } },
  };
  sent = [];
  stubDialog();
  vi.stubGlobal('ResizeObserver', class { observe() {} disconnect() {} });
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    const method = init.method ?? 'GET';
    sent.push({ method, path, body: init.body ? JSON.parse(String(init.body)) : undefined });
    const key = path.split('?')[0];
    const found = replies[method === 'GET' ? key : `${method} ${key}`];
    const { status = 200, data = null, error } = typeof found === 'function' ? found() : found;
    const failure = error && { message: '서버가 준 안내', fieldErrors: null, details: null, traceId: '', ...error };
    return new Response(JSON.stringify({ success: !error, data, error: failure ?? null }), { status });
  });
  // Next.js는 주소를 바로 바꿔도 useSearchParams에 알림
  const pushState = window.history.pushState.bind(window.history);
  vi.spyOn(window.history, 'pushState').mockImplementation((...args) => {
    pushState(...args);
    window.dispatchEvent(new Event('test:url'));
  });
});
afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

async function open(search = '') {
  window.history.replaceState(null, '', PATH + search);
  renderInArea('admin', <Page />);
  await screen.findByText(/건 · 최신순/);
}
const lastQuery = (api: string) =>
  new URLSearchParams(sent.filter(({ path }) => path.startsWith(`/api/admin/${api}?`)).at(-1)!.path.split('?')[1]);
const field = (label: string) => screen.getByLabelText<HTMLInputElement>(label);
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const text = () => screen.getByRole('table').textContent;

it('처음 열면 오늘을 포함한 최근 7일이고, 조건 초기화도 그 값으로 돌아간다', async () => {
  await open();
  expect([field('시작일').value, field('종료일').value]).toEqual(['2026-12-16', '2026-12-22']);
  expect(lastQuery('audit-logs').get('from')).toBe('2026-12-16');
  expect(lastQuery('audit-logs').get('to')).toBe('2026-12-22');
  expect(screen.queryByRole('button', { name: '조건 초기화' })).toBeNull();

  fireEvent.change(field('시작일'), { target: { value: '2026-12-01' } });
  fireEvent.change(field('작업 종류'), { target: { value: 'HOST_SUSPENDED' } });
  click('검색');
  await waitFor(() => expect(lastQuery('audit-logs').get('from')).toBe('2026-12-01'));
  expect(lastQuery('audit-logs').get('action')).toBe('HOST_SUSPENDED');

  fireEvent.click(await screen.findByRole('button', { name: '조건 초기화' }));
  await waitFor(() => expect(lastQuery('audit-logs').get('from')).toBe('2026-12-16'));
  expect(lastQuery('audit-logs').has('action')).toBe(false);
  expect(window.location.search).toBe('');
});

it('기간을 비우면 전체 기간을 찾는다', async () => {
  await open();
  fireEvent.change(field('시작일'), { target: { value: '' } });
  fireEvent.change(field('종료일'), { target: { value: '' } });
  click('검색');
  await waitFor(() => expect(lastQuery('audit-logs').has('from')).toBe(false));
  expect(lastQuery('audit-logs').has('to')).toBe(false);
  expect(field('시작일').value).toBe('');
});

it('탭을 바꾸면 조건이 처음 값으로 돌아가고, 조건을 초기화해도 탭은 남는다', async () => {
  await open('?from=2026-01-01&action=HOST_SUSPENDED&target=131');
  expect(field('운영자').textContent).toContain('박운영 (ops@gachibook.example, 비활성)');
  click('접근 기록');
  await screen.findByText('회원 상세');
  expect(window.location.search).toBe('?tab=ACCESS');
  expect(lastQuery('access-logs').get('from')).toBe('2026-12-16');
  expect(lastQuery('access-logs').has('target')).toBe(false);
  expect(lastQuery('access-logs').has('tab')).toBe(false);

  fireEvent.change(field('화면'), { target: { value: 'H-07' } });
  click('검색');
  fireEvent.click(await screen.findByRole('button', { name: '조건 초기화' }));
  await waitFor(() => expect(window.location.search).toBe('?tab=ACCESS'));

  click('파기 기록');
  await screen.findByText('조건에 맞는 기록이 없습니다.');
  expect(window.location.search).toBe('?tab=PURGE');
  expect(field('회원 번호').pattern).toBe('[0-9]*');
});

it('작업 기록의 행을 펼치면 그때 전후 값을 읽는다', async () => {
  replies['/api/admin/audit-logs/1/changes'] = {
    data: {
      erased: false,
      changes: [
        { label: '상태', before: '공개', after: '운영자 비공개' },
        { label: '이름', before: null, after: '값' },
      ],
    },
  };
  await open();
  expect(text()).toContain('2026-12-19 14:10');
  expect(text()).toContain('프로그램 비공개');
  expect(text()).toContain('사진이 다름');
  expect(text()).toContain('203.0.113.7');
  expect(sent.some(({ path }) => path.endsWith('/changes'))).toBe(false);

  click('4주 도자기 정규반 자세히');
  expect(await screen.findByText('상태: 공개')).toBeTruthy();
  expect(screen.getByText('상태: 운영자 비공개')).toBeTruthy();
  expect(screen.getByText('이름: -')).toBeTruthy();
});

it('전후 값을 읽지 못하면 펼친 자리에서 다시 시도하고, 바뀐 것이 없으면 알린다', async () => {
  let failed = false;
  replies['/api/admin/audit-logs/1/changes'] = () => {
    const first = !failed;
    failed = true;
    return first ? { status: 500, error: { code: 'TEMPORARY_ERROR' } } : { data: { erased: false, changes: [] } };
  };
  await open();
  click('4주 도자기 정규반 자세히');
  fireEvent.click(await screen.findByRole('button', { name: '다시 시도' }));
  expect(await screen.findByText('바뀐 값이 없습니다.')).toBeTruthy();
  expect(text()).toContain('4주 도자기 정규반');
});

it('지워진 값은 지웠다고, 이름이 없는 회원은 번호만 보인다', async () => {
  replies['/api/admin/audit-logs'] = page(
    action(1, { action: 'HOST_SUSPENDED', targetName: null, member: GONE, reason: null, erased: true }),
    action(2, { action: 'HOST_RELEASED', targetName: null, member: HOST, reason: null }),
  );
  replies['/api/admin/audit-logs/1/changes'] = { data: { erased: true, changes: [] } };
  await open();
  const [, gone, host] = screen.getAllByRole('row');
  expect(within(gone).getByText('회원 117')).toBeTruthy();
  expect(within(gone).getByText(ERASED)).toBeTruthy();
  expect(within(host).getByText('흙과손 (회원 131)')).toBeTruthy();
  expect(within(host).queryByText(ERASED)).toBeNull();

  click('회원 117 자세히');
  await waitFor(() => expect(screen.getAllByText(ERASED)).toHaveLength(2));
  expect(screen.queryByText('바뀐 값이 없습니다.')).toBeNull();
});

it('접근 기록은 본 사람, 화면과 종류, 대상이나 가린 검색어를 보인다', async () => {
  replies['/api/admin/access-logs'] = page(
    access(1, { subjects: [{ ...HOST, activityName: null }] }),
    access(2, {
      kind: 'LIST', actorType: 'HOST', operatorId: null, operatorName: null, operatorEmail: null,
      host: HOST, screen: 'H-07',
      subjects: [
        { memberId: 1, name: '손님하나', activityName: null },
        GONE,
        { memberId: 3, name: '손님셋', activityName: null },
      ],
      conditions: [{ label: '예약자 이름', value: '손***' }],
    }),
    access(3, {
      kind: 'LOGIN_FAILURE', operatorId: null, operatorName: null, operatorEmail: null,
      loginEmail: 'x@gachibook.example', screen: null,
    }),
    access(4, {
      kind: 'EXPORT', screen: 'A-08', conditions: [{ label: '이름', value: '김***' }],
      resultCount: 1234, original: true, reason: '정산 확인',
    }),
  );
  await open('?tab=ACCESS');
  const [, detail, list, login, file] = screen.getAllByRole('row').map((row) => row.textContent);
  expect(detail).toContain('박운영 (ops@gachibook.example)');
  expect(detail).toContain('한도예 (회원 131)');
  expect(list).toContain('흙과손 (회원 131)');
  expect(list).toContain('손님하나 (회원 1) 외 2명');
  expect(list).toContain('예약자 이름: 손***');
  expect(login).toContain('x@gachibook.example');
  expect(login).toContain('로그인 실패');
  expect(file).toContain('회원 목록');
  expect(file).toContain('원본 1,234건');

  expect(screen.getAllByRole('button', { name: /자세히$/ })).toHaveLength(2);
  click('흙과손 (회원 131) 자세히');
  expect(screen.getByText('회원 117')).toBeTruthy();
  expect(screen.getByText('손님셋 (회원 3)')).toBeTruthy();
  click('박운영 (ops@gachibook.example) 자세히');
  expect(screen.getByText('정산 확인')).toBeTruthy();
});

it('파기 기록은 회원 번호, 지운 항목, 사유, 처리 주체를 보인다', async () => {
  replies['/api/admin/purge-logs'] = page({
    id: 1, createdAt: '2026-12-19T05:10:00Z', memberId: 117, items: ['이름', '이메일'], reason: '회원 탈퇴', processedBy: '시스템',
  });
  await open('?tab=PURGE');
  expect(text()).toContain('회원 117이름, 이메일회원 탈퇴시스템');
});

it('점검 안 한 달을 메모와 함께 표시하고, 점검한 달은 누가 언제 했는지 보인다', async () => {
  let months = [
    month('2026-11'),
    month('2026-10', { checkedAt: '2026-11-02T01:00:00Z', checkedBy: '김최고', memo: '이상 없음' }),
  ];
  replies['/api/admin/audit-checks'] = () => ({ data: { months } });
  replies['POST /api/admin/audit-checks'] = () => {
    months = [month('2026-11', { checkedAt: '2026-12-21T15:30:00Z', checkedBy: '박운영' }), months[1]];
    return { status: 201 };
  };
  await open();
  expect(await screen.findByText('2026년 11월 기록의 점검 완료 표시가 없습니다.')).toBeTruthy();
  click('2026년 10월 점검 완료');
  expect(screen.getByText('김최고 · 2026-11-02 10:00 · 이상 없음')).toBeTruthy();

  click('2026년 11월 점검 완료 표시');
  const dialog = within(screen.getByRole('dialog', { name: '2026년 11월 점검 완료 표시' }));
  expect(dialog.getByText(/고칠 수 없습니다/)).toBeTruthy();
  expect(dialog.getByText(/개인정보를 적지 마십시오/)).toBeTruthy();
  fireEvent.change(dialog.getByLabelText('메모'), { target: { value: '가'.repeat(501) } });
  fireEvent.click(dialog.getByRole('button', { name: '점검 완료 표시' }));
  expect(await dialog.findByText('메모는 500자까지 입력하십시오.')).toBeTruthy();
  fireEvent.change(dialog.getByLabelText('메모'), { target: { value: ' 확인함 ' } });
  fireEvent.click(dialog.getByRole('button', { name: '점검 완료 표시' }));

  expect(await screen.findByText('2026년 11월 기록을 점검 완료로 표시했습니다.')).toBeTruthy();
  expect(sent.find(({ method }) => method === 'POST')?.body).toEqual({ month: '2026-11', memo: '확인함' });
  await waitFor(() => expect(screen.queryByText('2026년 11월 기록의 점검 완료 표시가 없습니다.')).toBeNull());
  expect(screen.getByRole('button', { name: '2026년 11월 점검 완료' })).toBeTruthy();
});

it('이미 표시한 달이면 알리고 다시 읽는다', async () => {
  let months = [month('2026-11')];
  replies['/api/admin/audit-checks'] = () => ({ data: { months } });
  replies['POST /api/admin/audit-checks'] = () => {
    months = [month('2026-11', { checkedAt: '2026-12-21T15:30:00Z', checkedBy: '김최고' })];
    return { status: 409, error: { code: 'ALREADY_PROCESSED', details: { currentStatus: 'CHECKED' } } };
  };
  await open();
  fireEvent.click(await screen.findByRole('button', { name: '2026년 11월 점검 완료 표시' }));
  await act(async () => {
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: '점검 완료 표시' }));
  });
  expect(await screen.findByText(/이미 처리되었습니다\. 현재 상태: 점검 완료/)).toBeTruthy();
  expect(await screen.findByRole('button', { name: '2026년 11월 점검 완료' })).toBeTruthy();
});

// 012 US1 시나리오 5
it('최고 관리자가 아니면 화면 대신 권한 없음을 보인다', async () => {
  const forbidden = { status: 403, error: { code: 'FORBIDDEN' } };
  replies['/api/admin/audit-logs'] = replies['/api/admin/audit-checks'] = forbidden;
  replies['/api/admin/audit-logs/filter-options'] = forbidden;
  renderInArea('admin', <Page />);
  expect(await screen.findByRole('heading', { name: '권한이 없는 메뉴입니다' })).toBeTruthy();
  expect(screen.queryByRole('heading', { name: '운영 기록' })).toBeNull();
});
