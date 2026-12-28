import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { stubDialog } from '@/lib/testing';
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
  '/api/program-hosts': [{ id: 7, activityName: '흙과손' }],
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
  await screen.findByText('0개');
}

const address = () => decodeURIComponent(window.location.search);

function openFilter(name: string) {
  // 고른 값이 있으면 칩 이름 뒤에 수가 붙음
  fireEvent.click(screen.getByRole('button', { name: new RegExp(`^${name}( \\d+)?$`) }));
  return within(screen.getByRole('dialog', { name }));
}

it('주소의 조건으로 찾고, 조건마다 하나씩 해제한다', async () => {
  await open('?keyword=도자기&hostId=7&categoryId=1&categoryId=4&sido=11&regionCode=11440&priceRangeId=3');
  expect(searches.at(-1)?.getAll('categoryId')).toEqual(['1', '4']);
  expect(searches.at(-1)?.get('size')).toBe('12');
  // 결과가 없으면 정렬을 숨긴다
  expect(screen.queryByRole('combobox', { name: '정렬' })).toBeNull();
  expect(await screen.findByRole('button', { name: '3만~5만 원 해제' })).toBeTruthy();

  fireEvent.click(await screen.findByRole('button', { name: '공예 해제' }));
  await waitFor(() => expect(address()).toBe('?keyword=도자기&hostId=7&categoryId=4&regionCode=11440&priceRangeId=3'));
  fireEvent.click(await screen.findByRole('button', { name: '서울 마포구 해제' }));
  fireEvent.click(await screen.findByRole('button', { name: '호스트: 흙과손 해제' }));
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

it('여러 시·도의 지역을 함께 고르고, 일부만 고른 시·도는 전체 칸에 일부 선택으로 보인다', async () => {
  await open('?regionCode=11440');
  const region = openFilter('지역');
  const whole = await region.findByRole<HTMLInputElement>('checkbox', { name: '서울 전체' });
  expect(whole.indeterminate).toBe(true);
  expect(region.getByRole('button', { name: '서울 1' })).toBeTruthy();

  fireEvent.click(region.getByRole('button', { name: '부산' }));
  fireEvent.click(region.getByRole('checkbox', { name: '부산 전체' }));
  expect(address()).toBe('?sido=26&regionCode=11440');
  expect(await screen.findByRole('button', { name: '부산 전체 해제' })).toBeTruthy();

  fireEvent.click(region.getByRole('button', { name: '서울 1' }));
  fireEvent.click(region.getByRole('checkbox', { name: '서울 전체' }));
  expect(address()).toBe('?sido=26&sido=11');
  expect(region.getByRole<HTMLInputElement>('checkbox', { name: '마포구' }).checked).toBe(false);
});

it('카테고리는 펼쳐 둔 칩으로 바로 켜고 끈다', async () => {
  await open('');
  const chips = within(await screen.findByRole('group', { name: '카테고리' }));
  act(() => {
    chips.getByRole('button', { name: '공예' }).click();
    chips.getByRole('button', { name: '요리' }).click();
  });
  expect(address()).toBe('?categoryId=1&categoryId=4');
  fireEvent.click(chips.getByRole('button', { name: '전체' }));
  expect(address()).toBe('');
});

it('입력을 멈추면 다른 조건은 두고 목록을 바꾼다', async () => {
  await open('?level=INTRO');
  const input = screen.getByRole<HTMLInputElement>('searchbox');
  fireEvent.focus(input);
  fireEvent.change(input, { target: { value: '도자기' } });
  await waitFor(() => expect(address()).toBe('?keyword=도자기&level=INTRO'));
  await waitFor(() => expect(searches.at(-1)?.get('keyword')).toBe('도자기'));
  expect(input.value).toBe('도자기');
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
  await open('?hostId=8&categoryId=1&categoryId=99&sido=99&regionCode=11999');
  await waitFor(() => expect(address()).toBe('?categoryId=1'));
  await waitFor(() => expect(searches.at(-1)?.toString()).toBe('categoryId=1&sort=schedule%2Casc&size=12'));
});

it('결과가 없으면 안내하고, 초기화하면 정렬만 남는다', async () => {
  await open('?keyword=없는말&level=INTRO&sort=price,asc');
  expect(screen.getByText('조건에 맞는 프로그램이 없어요. 조건을 바꿔 보세요.')).toBeTruthy();
  fireEvent.click(screen.getAllByRole('button', { name: '조건 초기화' })[0]);
  await waitFor(() => expect(address()).toBe('?sort=price,asc'));
  await screen.findByText('아직 등록된 프로그램이 없어요.');
  expect(screen.queryByRole('button', { name: '조건 초기화' })).toBeNull();
});
