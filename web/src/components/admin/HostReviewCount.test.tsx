import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, configure, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { ManageFrame } from '@/components/layout/ManageFrame';
import { AreaProvider } from '@/lib/area/AreaProvider';

import { adminMenu } from './AdminMenu';
import { PENDING_COUNT_API } from './HostReviewCount';

// 실제 usePathname처럼 주소가 바뀌면 쓰는 부품만 다시 그림
const location = vi.hoisted(() => ({ pathname: '', listeners: new Set<() => void>() }));
vi.mock('next/navigation', async () => {
  const { useSyncExternalStore } = await import('react');
  const subscribe = (onChange: () => void) => {
    location.listeners.add(onChange);
    return () => location.listeners.delete(onChange);
  };
  return { usePathname: () => useSyncExternalStore(subscribe, () => location.pathname) };
});
const move = (pathname: string) =>
  act(() => {
    location.pathname = pathname;
    location.listeners.forEach((notify) => notify());
  });

let count: number;
const fetchMock = vi.fn<(path: string) => Promise<Response>>(async () =>
  new Response(JSON.stringify({ success: true, data: { count }, error: null })),
);

// 느린 PC에서도 첫 조회를 기다리게 기본 1초보다 길게 둠
configure({ asyncUtilTimeout: 4000 });

beforeEach(() => {
  location.pathname = '/admin';
  count = 3;
  fetchMock.mockClear();
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function open(groups: Parameters<typeof adminMenu>[0]) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <AreaProvider area="admin">
        <ManageFrame menu={adminMenu(groups)}>본문</ManageFrame>
      </AreaProvider>
    </QueryClientProvider>,
  );
  return client;
}

const menuItem = () => screen.getByRole('link', { name: /입점 신청/ });
const group = (name: RegExp) => screen.getByRole('button', { name });

it('심사 대기 건수를 "입점 신청" 메뉴 옆에 보이고, 처리한 뒤에 다시 읽는다', async () => {
  const client = open(['BACKOFFICE']);
  // 대시보드로 들어오면 묶음이 닫혀 있어 이름 옆에 보임
  await waitFor(() => expect(group(/백오피스/).textContent).toContain('3'));
  fireEvent.click(group(/백오피스/));
  expect(group(/백오피스/).textContent).toBe('백오피스');
  await waitFor(() => expect(menuItem().textContent).toContain('3'));

  count = 2;
  await act(() => client.invalidateQueries({ queryKey: [PENDING_COUNT_API] }));
  await waitFor(() => expect(menuItem().textContent).toContain('2'));
});

it('화면을 옮기면 다시 읽고, 0이면 숫자를 보이지 않는다', async () => {
  open(['BACKOFFICE']);
  fireEvent.click(group(/백오피스/));
  await waitFor(() => expect(menuItem().textContent).toContain('3'));
  expect(fetchMock).toHaveBeenCalledTimes(1);

  count = 0;
  move('/admin/hosts');
  await waitFor(() => expect(menuItem().textContent).toBe('입점 신청'));
  expect(fetchMock).toHaveBeenCalledTimes(2);
});

it('백오피스 묶음이 없는 운영자에게는 메뉴가 없고 건수를 부르지 않는다', async () => {
  open(['CMS']);
  fireEvent.click(group(/CMS/));
  await act(async () => undefined);
  expect(screen.getByRole('link', { name: '카테고리' })).toBeTruthy();
  expect(screen.queryByRole('link', { name: /입점 신청/ })).toBeNull();
  expect(screen.queryByRole('link', { name: '호스트' })).toBeNull();
  expect(fetchMock).not.toHaveBeenCalled();
});
