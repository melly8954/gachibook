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

it('손님에게 보이는 모습은 저장하기 전의 소개와 승인된 활동명을 보인다', async () => {
  stubServer({ data: { ...PROFILE, nameRequest: { activityName: '흙공방', status: 'PENDING', rejectReason: null } } });
  renderInHostCenter(<Page />);
  const preview = await screen.findByRole('complementary', { name: '손님에게 보이는 모습' });
  expect(within(preview).getByText('도자기를 만들어요.')).toBeTruthy();
  fireEvent.change(screen.getByRole('textbox', { name: /소개/ }), { target: { value: '고친 소개' } });
  expect(within(preview).getByText('고친 소개')).toBeTruthy();
  expect(within(preview).getByText('흙과손')).toBeTruthy();
  expect(within(preview).queryByText('흙공방')).toBeNull();
});
