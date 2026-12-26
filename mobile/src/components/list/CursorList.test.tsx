import { QueryClient, QueryClientProvider, useInfiniteQuery } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react-native';

import { AppText } from '@/components/ui/AppText';

import { CursorList, type CursorPage } from './CursorList';

jest.mock('expo-router', () => ({ useIsFocused: () => true }));

const load = jest.fn<Promise<CursorPage<string>>, [string]>();

function List() {
  const query = useInfiniteQuery({
    queryKey: ['list'],
    queryFn: ({ pageParam }) => load(pageParam),
    initialPageParam: '',
    getNextPageParam: (page) => page.nextCursor,
  });
  return (
    <CursorList
      query={query}
      itemKey={(item) => item}
      renderItem={(item) => <AppText>{item}</AppText>}
      empty={<AppText>비었어요</AppText>}
    />
  );
}

const show = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: Infinity } } })}>
      <List />
    </QueryClientProvider>,
  );

beforeEach(() => load.mockReset());

it('앞 쪽이 비어도 다음이 있으면 이어 부르고, 겹친 항목은 한 번만 보인다', async () => {
  load
    .mockResolvedValueOnce({ items: [], nextCursor: 'a', totalElements: 2 })
    .mockResolvedValueOnce({ items: ['도자기', '향수', '도자기'], nextCursor: null, totalElements: null });
  await show();
  expect(await screen.findByText('향수')).toBeTruthy();
  expect(screen.getAllByText('도자기')).toHaveLength(1);
  expect(load.mock.calls).toEqual([[''], ['a']]);
});

it('끝까지 불러온 뒤에 비어 있어야 비었다고 안내한다', async () => {
  let finish: (page: CursorPage<string>) => void = () => undefined;
  load
    .mockResolvedValueOnce({ items: [], nextCursor: 'a', totalElements: 0 })
    .mockReturnValueOnce(new Promise((resolve) => (finish = resolve)));
  await show();
  await waitFor(() => expect(load).toHaveBeenCalledTimes(2));
  expect(screen.queryByText('비었어요')).toBeNull();
  finish({ items: [], nextCursor: null, totalElements: null });
  expect(await screen.findByText('비었어요')).toBeTruthy();
});
