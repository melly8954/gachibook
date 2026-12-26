import type { components } from '@gachibook/api-types';
import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

import { renderInArea, stubServer } from '@/lib/testing';

import Page from './page';

type Category = components['schemas']['AdminCategory'];

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }), usePathname: () => '/admin' }));

const category = (changes: Partial<Category>): Category => ({
  id: 1,
  name: '공예',
  icon: 'AMPHORA',
  hidden: false,
  programCount: 0,
  publicProgramCount: 0,
  version: 0,
  ...changes,
});
const USED = category({ programCount: 24, publicProgramCount: 3 });
const UNUSED = category({ id: 2, name: '음악' });

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const row = async (name: string) => within((await screen.findByText(name)).closest('tr')!);
const deleteButton = async (name: string) =>
  (await row(name)).getByRole<HTMLButtonElement>('button', { name: '삭제' });

it('숨김을 켜면 손님에게 안 보이게 되는 공개 프로그램 수를 보인다', async () => {
  stubServer({ data: { items: [USED, UNUSED] } }, { data: { ...USED, hidden: true, version: 1 } });
  renderInArea('admin', <Page />);
  const used = await row('공예');
  expect(used.queryByText(/손님에게 안 보이게 됩니다/)).toBeNull();
  fireEvent.click(used.getByRole('switch', { name: '공예 숨김' }));
  expect(await used.findByText('공개 프로그램 3개가 손님에게 안 보이게 됩니다.')).toBeTruthy();
});

it('공개 프로그램이 없으면 숨겨도 경고하지 않는다', async () => {
  stubServer({ data: { items: [category({ hidden: true, programCount: 2 })] } });
  renderInArea('admin', <Page />);
  await row('공예');
  expect(screen.queryByText(/손님에게 안 보이게 됩니다/)).toBeNull();
});

it('쓰는 프로그램이 있으면 삭제할 수 없고, 숨김만 할 수 있다고 알린다', async () => {
  stubServer({ data: { items: [USED, UNUSED] } });
  renderInArea('admin', <Page />);
  const blocked = await deleteButton('공예');
  expect(blocked.disabled).toBe(true);
  const reason = document.getElementById(blocked.getAttribute('aria-describedby')!);
  expect(reason?.textContent).toMatch(/숨길 수 있지만 삭제할 수 없습니다/);
  expect((await row('공예')).getByText('24개')).toBeTruthy();
  expect((await deleteButton('음악')).disabled).toBe(false);
});

it('그사이 쓰는 프로그램이 생겨 삭제가 거절되면 알리고 목록을 다시 읽는다', async () => {
  const sent = stubServer(
    { data: { items: [UNUSED] } },
    { status: 422, error: { code: 'CATEGORY_IN_USE' } },
    { data: { items: [{ ...UNUSED, programCount: 1 }] } },
  );
  renderInArea('admin', <Page />);
  fireEvent.click(await deleteButton('음악'));
  expect((await screen.findByRole('alert')).textContent).toMatch(/숨김만 할 수 있습니다/);
  await waitFor(async () => expect((await deleteButton('음악')).disabled).toBe(true));
  expect(sent.map(({ method }) => method)).toEqual(['GET', 'DELETE', 'GET']);
});
