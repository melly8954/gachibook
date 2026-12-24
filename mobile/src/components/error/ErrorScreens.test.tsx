import { useQuery } from '@tanstack/react-query';
import { router, Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen } from 'expo-router/testing-library';

import { ToastProvider } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { QueryView } from '@/components/list/QueryView';
import { AppText } from '@/components/ui/AppText';
import { ApiProvider } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';

const fetchMock = jest.fn();

function DataScreen() {
  const query = useQuery({ queryKey: ['item'], queryFn: () => apiFetch<string>('/api/items/1') });
  return (
    <Screen title="상세">
      <QueryView query={query}>{(data) => <AppText>{data}</AppText>}</QueryView>
    </Screen>
  );
}

const open = () =>
  renderRouter(
    {
      _layout: () => (
        <ToastProvider>
          <ApiProvider>
            <Stack screenOptions={{ headerShown: false }} />
          </ApiProvider>
        </ToastProvider>
      ),
      index: () => <AppText>홈 내용</AppText>,
      login: () => <AppText>로그인 내용</AppText>,
      'items/[id]': DataScreen,
    },
    { initialUrl: '/items/1?people=2' },
  );

const respond = (status: number, body: unknown = null) => ({ status, json: async () => body });

beforeEach(() => {
  fetchMock.mockReset();
  globalThis.fetch = fetchMock;
});

it.each([
  [404, '페이지를 찾을 수 없어요'],
  [403, '볼 수 없는 화면이에요'],
])('%d이면 "%s"와 홈, 이전 화면 버튼을 보인다', async (status, title) => {
  fetchMock.mockResolvedValue(respond(status));
  await open();
  expect(await screen.findByText(title)).toBeTruthy();
  expect(screen.getByRole('button', { name: '이전 화면' })).toBeTruthy();
  expect(screen.queryByRole('button', { name: '다시 시도' })).toBeNull();

  await fireEvent.press(screen.getByRole('button', { name: '홈으로' }));
  expect(await screen.findByText('홈 내용')).toBeTruthy();
});

it.each([
  ['서버 오류 500', () => Promise.resolve(respond(500))],
  ['네트워크 끊김', () => Promise.reject(new TypeError('Network request failed'))],
])('%s이면 일시 오류를 보이고, 다시 시도하면 내용을 보인다', async (_, fail) => {
  fetchMock.mockImplementationOnce(fail);
  fetchMock.mockResolvedValue(respond(200, { success: true, data: '도자기 클래스', error: null }));
  await open();
  expect(await screen.findByText('잠시 문제가 생겼어요')).toBeTruthy();
  expect(screen.getByRole('button', { name: '홈으로' })).toBeTruthy();

  await fireEvent.press(screen.getByRole('button', { name: '다시 시도' }));
  expect(await screen.findByText('도자기 클래스')).toBeTruthy();
});

it('401이면 원래 경로를 담아 로그인 화면을 열고, 그냥 돌아오면 다시 열지 않는다', async () => {
  fetchMock.mockResolvedValue(respond(401));
  const app = await open();
  expect(await screen.findByText('로그인 내용')).toBeTruthy();
  expect(app.getPathnameWithParams()).toBe(`/login?next=${encodeURIComponent('/items/1?people=2')}`);

  // 가려진 원래 화면에 오류가 반영된 뒤에 돌아감
  await screen.findByText('로그인하면 볼 수 있어요.', { includeHiddenElements: true });
  await act(() => router.back());
  expect(await screen.findByText('로그인하면 볼 수 있어요.')).toBeTruthy();
  expect(app.getPathname()).toBe('/items/1');
  expect(fetchMock).toHaveBeenCalledTimes(1);
});

it('001 SC-002: 다른 화면에서 돌아오면 다시 받는다', async () => {
  const answer = (data: string) => respond(200, { success: true, data, error: null });
  fetchMock.mockResolvedValueOnce(answer('정원 5명')).mockResolvedValue(answer('정원 4명'));
  await open();
  expect(await screen.findByText('정원 5명')).toBeTruthy();
  await act(() => router.push('/login'));
  await act(() => router.back());
  expect(await screen.findByText('정원 4명')).toBeTruthy();
});
