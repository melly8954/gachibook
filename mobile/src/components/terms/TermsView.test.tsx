import { Stack } from 'expo-router';
import { fireEvent, renderRouter, screen } from 'expo-router/testing-library';

import TermsIndex from '@/app/terms/index';
import TermsScreen from '@/app/terms/[type]';
import { ToastProvider } from '@/components/feedback/Toast';
import { AppText } from '@/components/ui/AppText';
import { ApiProvider } from '@/lib/api/ApiProvider';

const version = (versionNo: number, effectiveDate: string, body: string) => ({
  id: versionNo,
  versionNo,
  effectiveDate,
  body,
});
const TERMS = {
  TERMS_OF_SERVICE: {
    current: version(2, '2026-11-01', '지금 내용'),
    upcoming: version(3, '2027-01-15', '바뀔 내용'),
  },
  PRIVACY_POLICY: { current: version(1, '2026-12-24', '처리방침 내용'), upcoming: null },
};

const open = (initialUrl: string) =>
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
      'terms/index': TermsIndex,
      'terms/[type]': TermsScreen,
    },
    { initialUrl },
  );

beforeEach(() => {
  globalThis.fetch = jest.fn(async (url: string) => {
    const type = url.split('/').pop() as keyof typeof TERMS;
    return { status: 200, json: async () => ({ success: true, data: { type, ...TERMS[type] }, error: null }) };
  }) as unknown as typeof fetch;
});

it('종류를 고르지 않으면 이용약관의 현재 버전을 보인다', async () => {
  const app = await open('/terms');
  expect(await screen.findByText('지금 내용')).toBeTruthy();
  expect(app.getPathname()).toBe('/terms/service');
  expect(screen.getByText('버전 2 · 2026년 11월 1일부터 시행 중이에요.')).toBeTruthy();
  expect(screen.getByText('바뀐 내용은 2027년 1월 15일에 시행돼요.')).toBeTruthy();
});

it('시행 예정 버전과 다른 종류로 바꿔 본다', async () => {
  const app = await open('/terms/service');
  await fireEvent.press(await screen.findByRole('tab', { name: '시행 예정' }));
  expect(await screen.findByText('바뀔 내용')).toBeTruthy();
  expect(screen.getByText('버전 3 · 2027년 1월 15일부터 시행돼요.')).toBeTruthy();

  await fireEvent.press(screen.getByRole('tab', { name: '개인정보처리방침' }));
  expect(await screen.findByText('처리방침 내용')).toBeTruthy();
  expect(app.getPathnameWithParams()).toBe('/terms/privacy-policy');
  expect(screen.queryByRole('tab', { name: '시행 예정' })).toBeNull();
});

it('주소로 시행 예정 버전을 열고, 없으면 현재 버전을 보인다', async () => {
  await open('/terms/service?version=upcoming');
  expect(await screen.findByText('바뀔 내용')).toBeTruthy();
  await open('/terms/privacy-policy?version=upcoming');
  expect(await screen.findByText('처리방침 내용')).toBeTruthy();
});

it('없는 종류는 E-01이다', async () => {
  await open('/terms/none');
  expect(await screen.findByText('페이지를 찾을 수 없어요')).toBeTruthy();
});
