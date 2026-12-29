import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInArea, stubDialog, stubServer } from '@/lib/testing';

import EditPage from './edit/page';
import Page from './page';

const router = { replace: vi.fn(), push: vi.fn(), back: vi.fn() };
vi.mock('next/navigation', () => ({ useRouter: () => router, usePathname: () => '/me' }));

const MEMBER = { id: 1, email: 'a@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 };
let wide: boolean;

beforeEach(() => {
  wide = true;
  stubDialog();
  router.replace.mockClear();
  vi.stubGlobal('matchMedia', () => ({ matches: wide, addEventListener: vi.fn(), removeEventListener: vi.fn() }));
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const click = (name: string) => fireEvent.click(screen.getByRole('button', { name }));

it('넓은 화면은 창에서 고치고, 저장하면 창을 닫고 바뀐 값을 보인다', async () => {
  const sent = stubServer({ data: MEMBER }, { data: { ...MEMBER, name: '이가치', version: 1 } });
  renderInArea('customer', <Page />);
  await screen.findByRole('button', { name: '기본 정보 바꾸기' });
  click('기본 정보 바꾸기');
  fireEvent.change(screen.getByRole('textbox', { name: /이름/ }), { target: { value: '이가치' } });
  click('저장');
  await waitFor(() => expect(screen.queryByRole('textbox')).toBeNull());
  expect(sent[1]).toMatchObject({ method: 'PUT', path: '/api/me', body: { name: '이가치', version: 0 } });
  expect(screen.getAllByText('이가치')).toHaveLength(2);
});

it('001 FR-012: 고치던 창을 닫으려 하면 묻고, 고친 것이 없으면 바로 닫는다', async () => {
  stubServer({ data: MEMBER });
  renderInArea('customer', <Page />);
  await screen.findByRole('button', { name: '비밀번호 바꾸기' });
  click('비밀번호 바꾸기');
  click('닫기');
  await waitFor(() => expect(screen.queryByLabelText(/^현재 비밀번호/)).toBeNull());

  click('기본 정보 바꾸기');
  fireEvent.change(screen.getByRole('textbox', { name: /이름/ }), { target: { value: '이가치' } });
  click('닫기');
  expect(await screen.findByText('이 화면에서 나갈까요?')).toBeTruthy();
  expect(screen.getByDisplayValue('이가치')).toBeTruthy();
  click('나가기');
  await waitFor(() => expect(screen.queryByDisplayValue('이가치')).toBeNull());
});

it('저장에 실패하면 창 뒤에 가려지지 않게 양식 안에서 알린다', async () => {
  stubServer({ data: MEMBER }, { status: 500, error: { code: 'INTERNAL_ERROR' } });
  renderInArea('customer', <Page />);
  await screen.findByRole('button', { name: '기본 정보 바꾸기' });
  click('기본 정보 바꾸기');
  fireEvent.change(screen.getByRole('textbox', { name: /이름/ }), { target: { value: '이가치' } });
  click('저장');
  const alert = await screen.findByRole('alert');
  expect(alert.closest('form')).not.toBeNull();
  expect(screen.getByDisplayValue('이가치')).toBeTruthy();
});

it('휴대폰 폭의 회원 정보 수정을 넓은 화면에서 열면 내 정보로 보낸다', async () => {
  stubServer({ data: MEMBER }, { data: MEMBER });
  const { unmount } = renderInArea('customer', <EditPage />);
  await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/me'));
  unmount();

  wide = false;
  router.replace.mockClear();
  renderInArea('customer', <EditPage />);
  expect(await screen.findByRole('button', { name: '이름·연락처 바꾸기' })).toBeTruthy();
  expect(router.replace).not.toHaveBeenCalled();
});
