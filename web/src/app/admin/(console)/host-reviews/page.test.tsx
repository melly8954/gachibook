import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, configure, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { AreaProvider } from '@/lib/area/AreaProvider';

import Page from './page';

const LIST = '/admin/host-reviews';

vi.mock('next/navigation', async () => {
  const { useSyncExternalStore } = await import('react');
  const subscribe = (onChange: () => void) => {
    window.addEventListener('test:url', onChange);
    return () => window.removeEventListener('test:url', onChange);
  };
  return {
    useSearchParams: () => new URLSearchParams(useSyncExternalStore(subscribe, () => window.location.search)),
  };
});

const fetchMock = vi.fn<(path: string) => Promise<Response>>(async () =>
  new Response(
    JSON.stringify({
      success: true,
      data: {
        items: [
          {
            id: 7,
            type: 'NAME_CHANGE',
            activityName: '흙과손공방',
            previousActivityName: '흙과손',
            memberName: '한도예',
            requestedAt: '2026-12-20T09:40:00Z',
            status: 'PENDING',
          },
        ],
        page: 1,
        size: 10,
        totalElements: 1,
        totalPages: 1,
      },
      error: null,
    }),
  ),
);

// 느린 PC에서도 첫 조회를 기다리게 기본 1초보다 길게 둠
configure({ asyncUtilTimeout: 4000 });

beforeEach(() => {
  fetchMock.mockClear();
  vi.stubGlobal('fetch', fetchMock);
  // jsdom에는 크기를 재는 기능이 없음
  vi.stubGlobal('ResizeObserver', class {
    observe() {}
    disconnect() {}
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
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

async function open(search = '') {
  window.history.replaceState(null, '', LIST + search);
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AreaProvider area="admin">
        <Page />
      </AreaProvider>
    </QueryClientProvider>,
  );
  await screen.findByRole('table');
}

const lastQuery = () => new URLSearchParams(fetchMock.mock.lastCall![0].split('?')[1]);
const chip = (name: string) => screen.queryByRole('button', { name: `${name} 해제` });
const statusField = () => screen.getByLabelText<HTMLSelectElement>('상태');

it('주소에 상태가 없으면 "상태: 심사 중"이 적용 중으로 보인다', async () => {
  await open();
  expect(chip('상태: 심사 중')).toBeTruthy();
  expect(statusField().value).toBe('PENDING');
  expect(lastQuery().get('status')).toBe('PENDING');
  expect(lastQuery().get('sort')).toBe('requestedAt,asc');
  expect(screen.getByRole('link', { name: '흙과손 → 흙과손공방' }).getAttribute('href')).toBe(`${LIST}/7`);
});

it('상태 조건을 해제하면 모든 상태를 보고, 초기화하면 처음 모습으로 돌아간다', async () => {
  await open();
  fireEvent.click(chip('상태: 심사 중')!);
  await waitFor(() => expect(lastQuery().get('status')).toBe('ALL'));
  expect(window.location.search).toBe('?status=ALL');
  expect(chip('상태: 심사 중')).toBeNull();
  expect(statusField().value).toBe('');

  fireEvent.click(await screen.findByRole('button', { name: '조건 초기화' }));
  await waitFor(() => expect(chip('상태: 심사 중')).toBeTruthy());
  expect(window.location.search).toBe('');
});

it('상태에서 "전체"를 골라 검색해도 모든 상태를 보고, 다른 조건은 남는다', async () => {
  await open('?type=NAME_CHANGE');
  fireEvent.change(statusField(), { target: { value: '' } });
  fireEvent.click(screen.getByRole('button', { name: '검색' }));
  await waitFor(() => expect(lastQuery().get('status')).toBe('ALL'));
  expect(lastQuery().get('type')).toBe('NAME_CHANGE');

  fireEvent.change(statusField(), { target: { value: 'PENDING' } });
  fireEvent.click(screen.getByRole('button', { name: '검색' }));
  await waitFor(() => expect(window.location.search).toBe('?type=NAME_CHANGE'));
});
