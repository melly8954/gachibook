import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { stubDialog } from '@/components/program/testing';
import { AreaProvider } from '@/lib/area/AreaProvider';

import Page from './page';

// Next.js처럼 replaceState로 바꾼 주소를 화면에 알림
vi.mock('next/navigation', async () => {
  const { useSyncExternalStore } = await import('react');
  const subscribe = (notify: () => void) => {
    window.addEventListener('address', notify);
    return () => window.removeEventListener('address', notify);
  };
  return {
    usePathname: () => '/programs',
    useRouter: () => ({}),
    useSearchParams: () => new URLSearchParams(useSyncExternalStore(subscribe, () => window.location.search)),
  };
});

const OPTIONS: Record<string, unknown[]> = {
  '/api/categories': [
    { id: 1, name: '공예', icon: 'AMPHORA' },
    { id: 4, name: '요리', icon: 'CHEF_HAT' },
  ],
  '/api/program-regions': [
    { sido: '11', name: '서울특별시', regions: [{ regionCode: '11440', name: '마포구' }, { regionCode: '11140', name: '중구' }] },
    { sido: '26', name: '부산광역시', regions: [{ regionCode: '26350', name: '해운대구' }] },
  ],
  '/api/price-ranges': [{ id: 3, lowerBound: 30000, upperBound: 50000 }],
};

const replaceState = window.history.replaceState.bind(window.history);
const scrollTo = vi.fn();
let searches: URLSearchParams[];

beforeEach(() => {
  searches = [];
  stubDialog();
  scrollTo.mockClear();
  vi.stubGlobal('scrollTo', scrollTo);
  vi.stubGlobal('IntersectionObserver', class {
    observe() {}
    disconnect() {}
  });
  vi.stubGlobal('fetch', async (path: string) => {
    const url = new URL(path, 'http://localhost');
    let data: unknown = { items: OPTIONS[url.pathname] };
    if (url.pathname === '/api/programs') {
      searches.push(url.searchParams);
      data = { items: [], nextCursor: null, totalElements: 0 };
    }
    return new Response(JSON.stringify({ success: true, data, error: null }));
  });
  vi.spyOn(window.history, 'replaceState').mockImplementation((...args) => {
    replaceState(...args);
    window.dispatchEvent(new Event('address'));
  });
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  localStorage.clear();
});

async function open(search: string) {
  replaceState(null, '', `/programs${search}`);
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AreaProvider area="customer">
        <Page />
      </AreaProvider>
    </QueryClientProvider>,
  );
  await screen.findByText(/^0건/);
}

const address = () => decodeURIComponent(window.location.search);

function openFilter(name: string) {
  // 고른 값이 있으면 칩 이름 뒤에 수가 붙음
  fireEvent.click(screen.getByRole('button', { name: new RegExp(`^${name}( \\d+)?$`) }));
  return within(screen.getByRole('dialog', { name }));
}

it('주소의 조건으로 찾고, 조건마다 하나씩 해제한다', async () => {
  await open('?keyword=도자기&categoryId=1&categoryId=4&sido=11&regionCode=11440&priceRangeId=3');
  expect(searches.at(-1)?.getAll('categoryId')).toEqual(['1', '4']);
  expect(screen.getByText('0건 · 가까운 일정순')).toBeTruthy();
  expect(screen.getByRole('button', { name: '가격대: 3만~5만 원 해제' })).toBeTruthy();

  fireEvent.click(await screen.findByRole('button', { name: '카테고리: 공예 해제' }));
  await waitFor(() => expect(address()).toBe('?keyword=도자기&categoryId=4&sido=11&regionCode=11440&priceRangeId=3'));
  // 시·군·구를 해제하면 시·도 조건이 남는다
  fireEvent.click(await screen.findByRole('button', { name: '지역: 서울특별시 마포구 해제' }));
  fireEvent.click(await screen.findByRole('button', { name: '지역: 서울특별시 해제' }));
  await waitFor(() => expect(address()).toBe('?keyword=도자기&categoryId=4&priceRangeId=3'));
  expect(scrollTo).toHaveBeenLastCalledWith(0, 0);
});

it('고르는 즉시 적용하고, 잇달아 골라도 모두 남는다', async () => {
  await open('');
  const levels = openFilter('난이도');
  act(() => {
    levels.getByRole('checkbox', { name: '입문' }).click();
    levels.getByRole('checkbox', { name: '고급' }).click();
  });
  expect(address()).toBe('?level=INTRO&level=ADVANCED');
  const checked = levels.getAllByRole('checkbox', { checked: true });
  expect(checked).toHaveLength(2);
  fireEvent.click(screen.getByRole('button', { name: '예약 가능한 것만' }));
  await waitFor(() => expect(searches.at(-1)?.get('bookableOnly')).toBe('true'));
});

it('다른 시·도를 고르면 고른 시·군·구를 비운다', async () => {
  await open('?sido=11&regionCode=11440');
  const region = openFilter('지역');
  fireEvent.change(region.getByRole('combobox', { name: '시·도' }), { target: { value: '26' } });
  expect(address()).toBe('?sido=26');
  expect(region.getAllByRole('checkbox')).toHaveLength(1);
});

it('빠른 날짜를 켜고 끄며, 다 치지 않은 날짜와 종료일보다 늦은 시작일을 다룬다', async () => {
  await open('');
  const dates = openFilter('날짜');
  fireEvent.click(dates.getByRole('button', { name: '오늘' }));
  expect(address()).toMatch(/^\?dateFrom=(\S{10})&dateTo=\1$/);
  fireEvent.click(dates.getByRole('button', { name: '오늘' }));
  expect(address()).toBe('');

  fireEvent.change(dates.getByLabelText('시작일'), { target: { value: '0002-01-09' } });
  expect(address()).toBe('');
  fireEvent.blur(dates.getByLabelText('시작일'));
  expect((dates.getByLabelText('시작일') as HTMLInputElement).value).toBe('');

  fireEvent.change(dates.getByLabelText('종료일'), { target: { value: '2100-01-10' } });
  fireEvent.change(dates.getByLabelText('시작일'), { target: { value: '2100-01-09' } });
  expect(address()).toBe('?dateFrom=2100-01-09&dateTo=2100-01-10');
  fireEvent.change(dates.getByLabelText('시작일'), { target: { value: '2100-02-01' } });
  expect(address()).toBe('?dateFrom=2100-02-01');
});

it('없어진 카테고리와 지역은 주소와 조건에서 뺀다', async () => {
  await open('?categoryId=1&categoryId=99&sido=11&regionCode=11999');
  await waitFor(() => expect(address()).toBe('?categoryId=1&sido=11'));
  await waitFor(() => expect(searches.at(-1)?.toString()).toBe('categoryId=1&sido=11&sort=schedule%2Casc'));
});

it('결과가 없으면 안내하고, 초기화하면 정렬만 남는다', async () => {
  await open('?keyword=없는말&level=INTRO&sort=price,asc');
  expect(screen.getByText('조건에 맞는 프로그램이 없어요. 조건을 바꿔 보세요.')).toBeTruthy();
  fireEvent.click(screen.getAllByRole('button', { name: '조건 초기화' })[0]);
  await waitFor(() => expect(address()).toBe('?sort=price,asc'));
  await screen.findByText('아직 등록된 프로그램이 없어요.');
  expect(screen.queryByRole('button', { name: '조건 초기화' })).toBeNull();
});
