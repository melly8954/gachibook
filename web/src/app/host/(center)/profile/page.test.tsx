import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { renderInHostCenter, stubDialog, stubServer } from '@/lib/testing';

import Page from './page';

vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
  usePathname: () => '/host/profile',
}));
// 따로 서버를 부르며 ResignSection.test.tsx가 확인함
vi.mock('./ResignSection', () => ({ ResignSection: () => null }));
// 따로 서버를 부르며 PushSetting.test.tsx가 확인함
vi.mock('@/components/notification/PushSetting', () => ({ PushSetting: () => null }));
vi.mock('@/components/notification/BrowserPushSwitch', () => ({ BrowserPushSwitch: () => null }));

const PROFILE = {
  activityName: '흙과손',
  kind: 'INDIVIDUAL',
  intro: '도자기를 만들어요.',
  phone: '01012345678',
  businessName: null,
  businessNumber: null,
  profileImage: null,
  spaceImages: [],
  nameRequest: null,
  version: 1,
};

beforeEach(stubDialog);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const openButton = () => screen.findByRole('button', { name: '활동명 변경 요청' });
const nameField = () => screen.queryByRole('textbox', { name: /새 활동명/ });

it('새 활동명 칸은 버튼을 눌러야 보이고, 취소하면 입력을 버리고 닫는다', async () => {
  stubServer({ data: PROFILE });
  renderInHostCenter(<Page />);
  fireEvent.click(await openButton());
  expect(document.activeElement).toBe(nameField());
  fireEvent.change(nameField()!, { target: { value: '흙공방' } });
  fireEvent.click(screen.getByRole('button', { name: '취소' }));
  expect(nameField()).toBeNull();
  expect(document.activeElement).toBe(await openButton());
  fireEvent.click(await openButton());
  expect((nameField() as HTMLInputElement).value).toBe('');
});

it('요청하면 칸을 닫고 심사 상태를 보이며, 고치던 프로필은 남긴다', async () => {
  const nameRequest = { activityName: '흙공방', status: 'PENDING', rejectReason: null };
  const sent = stubServer({ data: PROFILE }, { data: { ...PROFILE, nameRequest } });
  renderInHostCenter(<Page />);
  fireEvent.click(await openButton());
  const intro = screen.getByRole<HTMLTextAreaElement>('textbox', { name: /소개/ });
  fireEvent.change(intro, { target: { value: '고친 소개' } });
  fireEvent.change(nameField()!, { target: { value: '흙공방' } });
  fireEvent.click(screen.getByRole('button', { name: '변경 요청' }));
  expect(await screen.findByText('변경 심사 중')).toBeTruthy();
  await waitFor(() => expect(nameField()).toBeNull());
  expect(sent[1]).toMatchObject({ method: 'PUT', body: { activityName: '흙공방' } });
  expect(intro.value).toBe('고친 소개');
});

const intro = () => screen.findByRole<HTMLTextAreaElement>('textbox', { name: /소개/ });
const phone = () => screen.getByRole<HTMLInputElement>('textbox', { name: /연락처/ });
const image = (imageId: number) => ({ imageId, url: `/${imageId}.png`, width: 40, height: 40 });

it('소개를 저장해도 적던 연락처는 남고, 다음 저장은 새 version으로 나머지를 그대로 보낸다', async () => {
  const saved = { ...PROFILE, intro: '고친 소개', version: 2 };
  const sent = stubServer({ data: PROFILE }, { data: saved }, { data: { ...saved, phone: '0212345678', version: 3 } });
  renderInHostCenter(<Page />);
  fireEvent.change(await intro(), { target: { value: '고친 소개' } });
  fireEvent.change(phone(), { target: { value: '0212345678' } });
  fireEvent.click(screen.getByRole('button', { name: '소개 저장' }));
  expect(await screen.findByText('소개를 저장했어요.')).toBeTruthy();
  expect(sent[1].body).toMatchObject({ intro: '고친 소개', phone: '01012345678', version: 1 });
  expect(phone().value).toBe('02-1234-5678');

  fireEvent.click(screen.getByRole('button', { name: '연락처와 사업자 정보 저장' }));
  expect(await screen.findByText('연락처와 사업자 정보를 저장했어요.')).toBeTruthy();
  expect(sent[2].body).toMatchObject({ intro: '고친 소개', phone: '02-1234-5678', version: 2 });
});

it('공간 사진은 순서를 바꾸거나 빼면 바로 저장하고, 저장하지 못하면 되돌린다', async () => {
  const profile = { ...PROFILE, spaceImages: [image(1), image(2)] };
  const sent = stubServer(
    { data: profile },
    { data: { ...profile, spaceImages: [image(2), image(1)], version: 2 } },
    { status: 500, error: { code: 'INTERNAL_ERROR' } },
  );
  renderInHostCenter(<Page />);
  const group = within(await screen.findByRole('group', { name: '공간 사진' }));
  const shown = () => group.getAllByRole('img').map((each) => each.getAttribute('src'));
  fireEvent.keyDown(group.getByRole('button', { name: '1번째 사진 순서 바꾸기' }), { key: 'ArrowRight' });
  expect(await screen.findByText('공간 사진의 순서를 바꿨어요.')).toBeTruthy();
  expect(sent[1].body).toMatchObject({ spaceImageIds: [2, 1], version: 1 });

  fireEvent.click(group.getAllByRole('button', { name: '사진 빼기' })[0]);
  expect(shown()).toEqual(['/1.png']);
  await waitFor(() => expect(shown()).toEqual(['/2.png', '/1.png']));
  expect(sent[2].body).toMatchObject({ spaceImageIds: [1], version: 2 });
});

it('사진 때문에 최신 값을 읽은 뒤에도, 다른 곳에서 고친 소개는 덮어쓰지 않는다', async () => {
  const profile = { ...PROFILE, profileImage: image(1) };
  const sent = stubServer(
    { data: profile },
    { status: 409, error: { code: 'CONFLICT_MODIFIED' } },
    { data: { ...profile, intro: '다른 창에서 고친 소개', version: 5 } },
    { status: 409, error: { code: 'CONFLICT_MODIFIED' } },
  );
  renderInHostCenter(<Page />);
  fireEvent.change(await intro(), { target: { value: '고친 소개' } });
  fireEvent.click(screen.getByRole('button', { name: '사진 빼기' }));
  await waitFor(() => expect(sent).toHaveLength(3));
  fireEvent.click(screen.getByRole('button', { name: '소개 저장' }));
  expect(await screen.findByText('다른 사용자가 먼저 수정했어요.')).toBeTruthy();
  expect(sent[3].body).toMatchObject({ intro: '고친 소개', version: 1 });
});
