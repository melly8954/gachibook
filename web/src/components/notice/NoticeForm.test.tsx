import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog } from '@/lib/testing';

import { NoticeCreate, NoticeEdit } from './NoticeEditor';

type Notice = components['schemas']['AdminNotice'];
type Reply = { status?: number; data?: unknown; error?: { code: string; details?: unknown; fieldErrors?: unknown } };

const replace = vi.fn();
vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace }), usePathname: () => '/admin/notices/7' }));
// jsdom은 사진을 읽지 못함
vi.mock('@/lib/image/checkImage', () => ({ checkImage: async () => null }));

const PHOTO = { imageId: 12, url: 'https://files.example/12.jpg', width: 1600, height: 900 };
const NEW_PHOTO = { imageId: 13, url: 'https://files.example/13.jpg', width: 800, height: 600 };

const notice = (changes: Partial<Notice> = {}): Notice => ({
  id: 7,
  title: '설 연휴 운영 안내',
  body: '연휴에는 쉽니다.',
  images: [],
  audience: 'ALL',
  pinned: false,
  operational: false,
  status: 'DRAFT',
  publishAt: null,
  notifyDue: false,
  notifiedAt: null,
  version: 2,
  ...changes,
});
const SCHEDULED = notice({ status: 'SCHEDULED', publishAt: '2027-01-05T00:00:00Z' });
const PUBLISHED = notice({ status: 'PUBLISHED', publishAt: '2026-12-18T00:00:00Z' });
const HIDDEN = notice({ status: 'HIDDEN', publishAt: '2026-12-18T00:00:00Z' });

let current: Notice;
let counts: Record<string, Reply>;
let onChange: (method: string, path: string) => Reply;
let sent: { method: string; path: string; body: Record<string, unknown> }[];

beforeEach(() => {
  stubDialog();
  replace.mockClear();
  current = notice();
  counts = { ALL: { data: { count: 1240 } }, HOST: { data: { count: 35 } } };
  onChange = () => ({ data: current });
  sent = [];
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    const method = init.method ?? 'GET';
    let reply: Reply;
    if (path === '/api/admin/images') {
      reply = { data: NEW_PHOTO };
    } else if (method !== 'GET') {
      sent.push({ method, path, body: init.body ? JSON.parse(String(init.body)) : undefined });
      reply = onChange(method, path);
    } else if (path.startsWith('/api/admin/notices/recipient-count?audience=')) {
      reply = counts[path.split('=')[1]];
    } else {
      reply = { data: path.startsWith('/api/admin/notices?') ? { items: [] } : current };
    }
    const { status = 200, data = null, error } = reply;
    const failure = error && { message: '', fieldErrors: null, details: null, traceId: '', ...error };
    return new Response(JSON.stringify({ success: !error, data, error: failure ?? null }), { status });
  });
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

async function open(opened?: Notice) {
  if (opened) {
    current = opened;
  }
  renderInArea('admin', opened ? <NoticeEdit id="7" /> : <NoticeCreate />);
  await screen.findByRole('textbox', { name: '제목' });
}
// 필수 칸은 이름 뒤에 표시가 붙음
const label = (name: string) => new RegExp(`^${name}`);
const field = (name: string) => screen.getByLabelText<HTMLInputElement>(label(name));
const fill = (name: string, value: string) => fireEvent.change(field(name), { target: { value } });
const body = () => screen.getByRole<HTMLTextAreaElement>('textbox', { name: '본문' });
const button = (name: string) => screen.queryByRole('button', { name });
const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));
const choose = (name: string) => fireEvent.click(screen.getByRole('radio', { name }));
const preview = () => screen.getByRole('region', { name: '미리보기' });

it.each([
  ['작성 중', notice(), ['삭제']],
  ['게시 예약', SCHEDULED, ['삭제']],
  ['게시', PUBLISHED, ['숨김']],
  ['숨김', HIDDEN, ['다시 보이기']],
])('%s 공지의 버튼: 게시 전 공지만 삭제하고, 게시한 공지는 숨김만 한다', async (_, opened, buttons) => {
  await open(opened);
  expect(['삭제', '숨김', '다시 보이기'].filter(button)).toEqual(buttons);
  expect(button('저장')).toBeTruthy();
});

it('새 공지는 작성 중으로 시작하고, 게시 예약을 고를 때만 시각을 받아 한국 시각으로 보낸다', async () => {
  onChange = () => ({ data: SCHEDULED });
  await open();
  expect(screen.getByRole<HTMLInputElement>('radio', { name: '작성 중' }).checked).toBe(true);
  expect(screen.queryByLabelText(label('게시 날짜'))).toBeNull();
  fill('제목', '설 연휴 운영 안내');
  fireEvent.change(body(), { target: { value: '연휴에는 쉽니다.' } });
  choose('게시 예약');
  click('저장');
  expect(await screen.findByText('게시 시각을 고르십시오.')).toBeTruthy();
  expect(sent).toEqual([]);

  fill('게시 날짜', '2027-01-05');
  fill('게시 시각', '09:00');
  click('저장');
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/admin/notices/7'));
  expect(sent).toEqual([
    {
      method: 'POST',
      path: '/api/admin/notices',
      body: {
        title: '설 연휴 운영 안내',
        body: '연휴에는 쉽니다.',
        audience: 'ALL',
        pinned: false,
        operational: false,
        publish: { mode: 'SCHEDULED', at: '2027-01-05T09:00:00+09:00' },
      },
    },
  ]);
});

it('게시 예약은 정한 시각을 보이고 작성 중으로 되돌릴 수 있다', async () => {
  onChange = () => ({ data: notice({ version: 3 }) });
  await open(SCHEDULED);
  expect(field('게시 날짜').value).toBe('2027-01-05');
  expect(field('게시 시각').value).toBe('09:00');
  choose('작성 중');
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0]).toMatchObject({ method: 'PUT', body: { publish: { mode: 'DRAFT' }, version: 2 } });
});

it('게시한 공지는 게시 시각을 바꿀 수 없고, 저장할 때 게시 방법을 보내지 않는다', async () => {
  onChange = () => ({ data: { ...PUBLISHED, version: 3 } });
  await open(PUBLISHED);
  expect(screen.queryByRole('radio', { name: '작성 중' })).toBeNull();
  expect(screen.queryByLabelText(label('게시 날짜'))).toBeNull();
  expect(screen.getByText('2026-12-18 09:00')).toBeTruthy();
  fill('제목', '고친 제목');
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(1));
  expect(sent[0].body).toMatchObject({ title: '고친 제목', publish: null, version: 2 });
});

it('서버가 거절한 게시 시각의 오류를 날짜 칸에 보인다', async () => {
  onChange = () => ({
    status: 400,
    error: { code: 'VALIDATION_FAILED', fieldErrors: [{ field: 'publish.at', message: '지금보다 뒤로 골라 주세요.' }] },
  });
  await open(SCHEDULED);
  click('저장');
  expect(await screen.findByText('지금보다 뒤로 골라 주세요.')).toBeTruthy();
  await waitFor(() => expect(document.activeElement).toBe(field('게시 날짜')));
});

async function insertImage(alt: string) {
  click('이미지 넣기');
  const dialog = within(await screen.findByRole('dialog', { name: '이미지 넣기' }));
  const insert = dialog.getByRole<HTMLButtonElement>('button', { name: '넣기' });
  expect(insert.disabled).toBe(true);
  fireEvent.change(dialog.getByLabelText('사진 추가'), {
    target: { files: [new File(['x'], 'a.png', { type: 'image/png' })] },
  });
  await waitFor(() => expect(insert.disabled).toBe(false));
  fireEvent.change(dialog.getByLabelText('이미지 설명'), { target: { value: alt } });
  fireEvent.click(insert);
}

it('올린 이미지를 커서 자리에 설명과 함께 넣고 미리보기에 보인다', async () => {
  await open(notice({ body: '앞 문단\n\n뒤 문단' }));
  body().setSelectionRange(4, 4);
  await insertImage('연휴 [운영] 시간표');
  await waitFor(() => expect(body().value).toBe('앞 문단\n\n![연휴 \\[운영\\] 시간표](image:13)\n\n뒤 문단'));
  const image = await within(preview()).findByRole('img', { name: '연휴 [운영] 시간표' });
  expect(image.getAttribute('src')).toBe(NEW_PHOTO.url);
});

it('설명을 비우면 꾸밈 이미지로 넣는다', async () => {
  await open(notice({ body: '' }));
  await insertImage('  ');
  await waitFor(() => expect(body().value).toBe('![](image:13)'));
  await waitFor(() => expect(preview().querySelector('img')?.getAttribute('alt')).toBe(''));
});

it('미리보기는 본문에서 지운 사진과 서버가 찾지 않는 표기를 보이지 않는다', async () => {
  await open(notice({ body: '![표](image:12)', images: [PHOTO] }));
  expect(within(preview()).getByRole('img', { name: '표' })).toBeTruthy();
  fireEvent.change(body(), { target: { value: '![표](<image:12>)' } });
  await waitFor(() => expect(preview().querySelector('img')).toBeNull());
});

it('삭제는 확인 창을 거치고 목록으로 간다', async () => {
  onChange = () => ({ data: null });
  await open(SCHEDULED);
  click('삭제');
  const dialog = await screen.findByRole('dialog', { name: '공지를 삭제하시겠습니까?' });
  expect(sent).toEqual([]);
  fireEvent.click(within(dialog).getByRole('button', { name: '공지 삭제' }));
  await waitFor(() => expect(replace).toHaveBeenCalledWith('/admin/notices'));
  expect(sent[0]).toMatchObject({ method: 'DELETE', path: '/api/admin/notices/7?version=2' });
});

it('숨긴 뒤에도 고치던 입력이 남고, 이어서 저장하면 올라간 버전을 보낸다', async () => {
  onChange = (method) => ({ data: { ...HIDDEN, version: method === 'POST' ? 3 : 4 } });
  await open(PUBLISHED);
  fill('제목', '고치던 제목');
  click('숨김');
  expect(await screen.findByRole('button', { name: '다시 보이기' })).toBeTruthy();
  expect(field('제목').value).toBe('고치던 제목');
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(2));
  expect(sent[0]).toMatchObject({ path: '/api/admin/notices/7/hide', body: { version: 2 } });
  expect(sent[1].body).toMatchObject({ title: '고치던 제목', version: 3 });
});

it('저장하는 사이 게시됐으면 알리고 입력을 남기며, 다시 불러오면 게시한 공지로 바뀐다', async () => {
  onChange = () => ({ status: 409, error: { code: 'ALREADY_PROCESSED', details: { currentStatus: 'PUBLISHED' } } });
  await open(SCHEDULED);
  fill('제목', '고치던 제목');
  click('저장');
  expect(await screen.findByText('현재 상태: 게시')).toBeTruthy();
  expect(field('제목').value).toBe('고치던 제목');
  current = { ...PUBLISHED, version: 3 };
  click('최신 내용 불러오기');
  expect(await screen.findByRole('button', { name: '숨김' })).toBeTruthy();
  expect(field('제목').value).toBe('설 연휴 운영 안내');
  expect(screen.queryByText('현재 상태: 게시')).toBeNull();
});

it('삭제하려는 사이 게시됐으면 창을 닫고 알린다', async () => {
  onChange = () => ({ status: 409, error: { code: 'ALREADY_PROCESSED', details: { currentStatus: 'PUBLISHED' } } });
  await open(SCHEDULED);
  click('삭제');
  fireEvent.click(await screen.findByRole('button', { name: '공지 삭제' }));
  expect(await screen.findByText('현재 상태: 게시')).toBeTruthy();
  expect(screen.queryByRole('dialog', { name: '공지를 삭제하시겠습니까?' })).toBeNull();
  current = { ...PUBLISHED, version: 3 };
  click('최신 내용 불러오기');
  expect(await screen.findByRole('button', { name: '숨김' })).toBeTruthy();
});

const markOperational = () => fireEvent.click(screen.getByRole('checkbox', { name: '운영 안내' }));

it('운영 안내를 켜면 알림이 갈 대상과 인원을 저장하기 전에 보인다', async () => {
  await open();
  expect(screen.queryByText(/알림이 갑니다/)).toBeNull();
  markOperational();
  choose('지금 게시');
  expect(await screen.findByText('게시하면 회원 1,240명에게 알림이 갑니다.')).toBeTruthy();
  choose('호스트 대상');
  expect(await screen.findByText('게시하면 호스트 35명에게 알림이 갑니다.')).toBeTruthy();
  markOperational();
  expect(screen.queryByText(/알림이 갑니다/)).toBeNull();
  expect(sent).toEqual([]);
});

it.each([
  ['게시 예약', SCHEDULED],
  ['작성 중', notice()],
])('%s이면 보낼 때의 인원과 다를 수 있다고 알린다', async (_, opened) => {
  await open({ ...opened, operational: true });
  expect(
    await screen.findByText(/회원 1,240명에게 알림이 갑니다\. 인원은 보낼 때 달라질 수 있습니다\.$/),
  ).toBeTruthy();
});

it('인원을 불러오지 못해도 알림이 간다고 알리고 저장할 수 있다', async () => {
  counts.ALL = { status: 403, error: { code: 'FORBIDDEN' } };
  await open({ ...SCHEDULED, operational: true });
  expect(await screen.findByText(/회원에게 알림이 갑니다\. 인원은 불러오지 못했습니다\.$/)).toBeTruthy();
  click('저장');
  await waitFor(() => expect(sent).toHaveLength(1));
});

it('이미 게시한 공지는 운영 안내를 새로 켜도 알림이 가지 않는다고 알린다', async () => {
  await open(PUBLISHED);
  markOperational();
  expect(screen.getByText('이미 게시한 공지라 운영 안내를 켜도 알림이 가지 않습니다.')).toBeTruthy();
  expect(screen.queryByText(/알림이 갑니다/)).toBeNull();
});

it('알림을 보낸 공지는 보낸 시각을 보인다', async () => {
  await open({ ...PUBLISHED, operational: true, notifiedAt: '2026-12-18T00:01:00Z' });
  expect(screen.getByText('2026-12-18 09:01에 알림을 보냈습니다. 다시 보내지 않습니다.')).toBeTruthy();
});

it('숨긴 공지에 보낼 알림이 남았으면 다시 보이기 전에 알린다', async () => {
  onChange = () => ({ data: { ...PUBLISHED, operational: true, notifyDue: true, version: 3 } });
  await open({ ...HIDDEN, operational: true, notifyDue: true });
  const warning = '다시 보이게 하면 대상 회원에게 알림이 갑니다.';
  const show = screen.getByRole('button', { name: '다시 보이기' });
  expect(document.getElementById(show.getAttribute('aria-describedby') ?? '')?.textContent).toBe(warning);
  fireEvent.click(show);
  await waitFor(() => expect(screen.queryByText(warning)).toBeNull());
});

it('숨긴 공지에 보낼 알림이 없으면 알리지 않는다', async () => {
  await open({ ...HIDDEN, operational: true, notifiedAt: '2026-12-18T00:01:00Z' });
  expect(screen.queryByText(/알림이 갑니다/)).toBeNull();
});
