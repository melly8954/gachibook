import { Stack } from 'expo-router';
import { act, fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library';
import { AppState, Linking } from 'react-native';

import TabsLayout from '@/app/(tabs)/_layout';
import BookingsScreen from '@/app/(tabs)/bookings';
import MeScreen from '@/app/(tabs)/me';
import LoginScreen from '@/app/login';
import MeEditScreen from '@/app/me/edit';
import PasswordResetConfirmScreen from '@/app/password-reset/confirm';
import SettingsScreen from '@/app/settings';
import SignupScreen from '@/app/signup';
import { ToastProvider } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { AppText } from '@/components/ui/AppText';
import { ApiProvider } from '@/lib/api/ApiProvider';
import { clearTokens, readTokens, saveTokens } from '@/lib/member/tokenStore';

const TOKENS = { accessToken: 'access', refreshToken: 'refresh' };
const MEMBER = { id: 1, email: 'gachi@example.com', name: '김가치', phone: '01012345678', host: false, version: 0 };
// 올해 날짜는 연도 없이 보이므로, 실행하는 해와 겹치지 않는 먼 미래
const DELETION = '2099-01-01T03:00:00Z';

const ok = (data: unknown) => ({ status: 200, json: async () => ({ success: true, data, error: null }) });
const fail = (status: number, code: string, message = '', details: unknown = null) => ({
  status,
  json: async () => ({ success: false, data: null, error: { code, message, fieldErrors: null, details, traceId: '' } }),
});

type Answer = (json: Record<string, unknown>) => unknown;
/** `메서드 경로`마다의 답. 테스트가 바꿔 쓴다 */
let answers: Record<string, Answer>;
let calls: { api: string; json: Record<string, unknown> }[];
const sentTo = (api: string) => calls.filter((call) => call.api === api).map(({ json }) => json);

let termsId: number;

beforeEach(async () => {
  termsId = 1;
  calls = [];
  answers = {
    'GET /api/me': () => ok(MEMBER),
    'GET /api/bookings': () => ok({ items: [], nextCursor: null, totalElements: 0 }),
    'GET /api/me/withdrawal': () => ok({ deletionScheduledAt: DELETION }),
    'POST /api/me/withdrawal': () => ok({ deletionScheduledAt: DELETION }),
    'POST /api/auth/login': () => ok({ tokens: TOKENS }),
    'POST /api/auth/signup': () => ok({ tokens: TOKENS }),
    'POST /api/auth/email-codes': () => ok({ expiresInSeconds: 600, resendAfterSeconds: 60 }),
    'POST /api/auth/email-codes/verify': () => ok({ verificationToken: 'verified', expiresInSeconds: 1800 }),
    'POST /api/auth/password-resets/verify': () => ok(null),
    'GET /api/terms/TERMS_OF_SERVICE': () => ok({ current: { id: termsId } }),
    'GET /api/terms/PRIVACY_CONSENT': () => ok({ current: { id: termsId + 100 } }),
  };
  globalThis.fetch = jest.fn(async (url: string, init: { method: string; body?: string }) => {
    const api = `${init.method} ${new URL(url).pathname}`;
    const json = init.body ? JSON.parse(init.body) : {};
    calls.push({ api, json });
    return answers[api]?.(json) ?? ok(null);
  }) as unknown as typeof fetch;
  await clearTokens();
});

const open = (initialUrl: string) =>
  renderRouter(
    {
      _layout: {
        default: () => (
          <ToastProvider>
            <ApiProvider>
              <Stack screenOptions={{ headerShown: false }} />
            </ApiProvider>
          </ToastProvider>
        ),
        unstable_settings: { anchor: '(tabs)' },
      },
      '(tabs)/_layout': TabsLayout,
      '(tabs)/index': () => (
        <Screen tab title="홈">
          <AppText>홈 내용</AppText>
        </Screen>
      ),
      '(tabs)/programs': () => null,
      '(tabs)/bookings': BookingsScreen,
      '(tabs)/me': MeScreen,
      'me/edit': MeEditScreen,
      settings: SettingsScreen,
      login: LoginScreen,
      signup: SignupScreen,
      'password-reset/index': () => <AppText>재설정 요청</AppText>,
      'password-reset/confirm': PasswordResetConfirmScreen,
      'terms/[type]': () => <Screen title="약관 전문" />,
    },
    { initialUrl },
  );

const press = (name: string | RegExp) => fireEvent.press(screen.getByRole('button', { name }));
const type = (label: string, text: string) => fireEvent.changeText(screen.getByLabelText(label), text);
const check = (label: string) => fireEvent.press(screen.getByRole('checkbox', { name: label }));

describe('C-07 로그인', () => {
  const login = async () => {
    await screen.findByLabelText('비밀번호');
    await type('이메일', 'gachi@example.com');
    await type('비밀번호', 'Gachi-2026!');
    await press('로그인');
  };

  it('001 FR-009: 로그인하면 원래 화면으로 돌아가 그 회원으로 보인다', async () => {
    const app = await open('/me');
    await waitFor(() => expect(app.getPathname()).toBe('/login'));
    await login();
    expect(await screen.findByText('김가치')).toBeTruthy();
    expect(app.getPathname()).toBe('/me');
    expect(await readTokens()).toEqual(TOKENS);
  });

  it('로그인에 실패하면 이유를 보이고 남는다', async () => {
    answers['POST /api/auth/login'] = () => fail(422, 'LOGIN_FAILED', '이메일 또는 비밀번호가 맞지 않아요.');
    const app = await open('/login');
    await login();
    expect(await screen.findByText('이메일 또는 비밀번호가 맞지 않아요.')).toBeTruthy();
    expect(app.getPathname()).toBe('/login');
  });

  it('004 FR-004: 탈퇴 유예 중이면 철회를 묻고, 철회하면 로그인된다', async () => {
    answers['POST /api/auth/login'] = () => fail(422, 'MEMBER_WITHDRAWAL_PENDING', '', { deletionScheduledAt: DELETION });
    answers['POST /api/auth/withdrawal-cancellation'] = () => ok({ tokens: TOKENS });
    const app = await open('/login?next=%2Fme');
    await login();
    expect(await screen.findByText(/2099년 1월 1일.*개인정보가 삭제될 예정이에요/)).toBeTruthy();
    expect(await readTokens()).toBeNull();
    await press('탈퇴 철회');
    await waitFor(() => expect(app.getPathname()).toBe('/me'));
    expect(await readTokens()).toEqual(TOKENS);
  });

  it('이미 로그인했으면 원래 화면으로 보낸다', async () => {
    await saveTokens(TOKENS);
    const app = await open('/login?next=%2Fme');
    await waitFor(() => expect(app.getPathname()).toBe('/me'));
  });
});

describe('C-08 회원가입', () => {
  const fill = async () => {
    await screen.findByLabelText('이메일, 필수');
    await type('이메일, 필수', 'gachi@example.com');
    await press('코드 받기');
    await fireEvent.changeText(await screen.findByLabelText('인증 코드, 필수'), '482107');
    await screen.findByLabelText('이메일, 필수');
    await waitFor(() => expect(screen.queryByLabelText('인증 코드, 필수')).toBeNull());
    await type('비밀번호, 필수', 'Gachi-2026!');
    await type('비밀번호 확인, 필수', 'Gachi-2026!');
    await type('이름, 필수', '김가치');
    await type('연락처, 필수', '010-1234-5678');
    await check('만 14세 이상이에요, 필수');
    await check('이용약관 동의, 필수');
    await check('개인정보 수집·이용 동의, 필수');
  };

  it('약관이 바뀌었으면 두 동의만 풀고, 다시 동의하면 새 약관으로 가입해 원래 화면으로 간다', async () => {
    answers['POST /api/auth/signup'] = () => fail(422, 'TERMS_OUTDATED');
    const app = await open('/signup?next=%2Fme');
    await fill();
    termsId = 2;
    await press('가입하기');
    expect(await screen.findByText(/약관이 바뀌었어요/)).toBeTruthy();
    expect(screen.getByDisplayValue('김가치')).toBeTruthy();
    expect(screen.getByRole('checkbox', { name: '만 14세 이상이에요, 필수', checked: true })).toBeTruthy();

    answers['POST /api/auth/signup'] = () => ok({ tokens: TOKENS });
    await check('이용약관 동의, 필수');
    await check('개인정보 수집·이용 동의, 필수');
    await press('가입하기');
    await waitFor(() => expect(app.getPathname()).toBe('/me'));
    expect(screen.queryByText('이 화면에서 나갈까요?')).toBeNull();
    expect(sentTo('POST /api/auth/signup')).toMatchObject([
      { verificationToken: 'verified', termsOfServiceId: 1, privacyConsentId: 101 },
      { verificationToken: 'verified', termsOfServiceId: 2, privacyConsentId: 102 },
    ]);
  });

  it('약관 전문을 보고 돌아와도 입력이 남고, 동의한 약관이 몰래 바뀌지 않는다', async () => {
    const app = await open('/signup');
    await fill();
    termsId = 2;
    await fireEvent.press(screen.getByRole('link', { name: '이용약관 보기' }));
    await waitFor(() => expect(app.getPathname()).toBe('/terms/service'));
    await press('뒤로 가기');
    await waitFor(() => expect(app.getPathname()).toBe('/signup'));
    expect(screen.getByDisplayValue('김가치')).toBeTruthy();
    await press('가입하기');
    await waitFor(() => expect(sentTo('POST /api/auth/signup')).toMatchObject([{ termsOfServiceId: 1 }]));
  });
});

describe('C-10 새 비밀번호', () => {
  it('004 R5: 링크의 # 뒤에서 토큰을 읽는다', async () => {
    await open('/password-reset/confirm#token=abc_-1');
    expect(await screen.findByLabelText('새 비밀번호, 필수')).toBeTruthy();
    expect(sentTo('POST /api/auth/password-resets/verify')).toEqual([{ token: 'abc_-1' }]);
  });

  it('토큰이 없거나 쓸 수 없으면 다시 요청하게 한다', async () => {
    answers['POST /api/auth/password-resets/verify'] = () => fail(422, 'PASSWORD_RESET_LINK_INVALID');
    const app = await open('/password-reset/confirm');
    expect(await screen.findByText('이 링크는 쓸 수 없어요')).toBeTruthy();
    expect(calls).toEqual([]);
    await act(async () => app.unmount());
    await open('/password-reset/confirm#token=used');
    expect(await screen.findByText('이 링크는 쓸 수 없어요')).toBeTruthy();
  });

  it('바꾸면 이 기기의 로그인도 끝내고 로그인 화면으로 보낸다', async () => {
    await saveTokens(TOKENS);
    answers['GET /api/me'] = () => fail(401, 'UNAUTHENTICATED');
    answers['POST /api/auth/refresh'] = () => fail(401, 'UNAUTHENTICATED');
    const app = await open('/password-reset/confirm#token=abc');
    await screen.findByLabelText('새 비밀번호, 필수');
    await type('새 비밀번호, 필수', 'Gachi-2027!');
    await type('새 비밀번호 확인, 필수', 'Gachi-2027!');
    await press('비밀번호 바꾸기');
    await waitFor(() => expect(app.getPathname()).toBe('/login'));
    expect(await screen.findByLabelText('비밀번호')).toBeTruthy();
    expect(await readTokens()).toBeNull();
  });
});

describe('001 FR-023: 로그인 전', () => {
  const pressTab = async (name: string) => {
    await screen.findByText('홈 내용');
    await fireEvent.press(screen.getByRole('button', { name: new RegExp(`^${name}`) }));
  };

  it.each([
    ['내 정보', '/me'],
    ['내 예약', '/bookings'],
  ])('%s 탭을 누르면 로그인 화면이 열리고, 뒤로 가면 보던 탭이 나온다', async (tab, path) => {
    const app = await open('/');
    await pressTab(tab);
    await waitFor(() => expect(app.getPathname()).toBe('/login'));
    expect(app.getSearchParams()).toEqual({ next: path });
    await press('뒤로 가기');
    await waitFor(() => expect(app.getPathname()).toBe('/'));
    expect(screen.getByText('홈 내용')).toBeTruthy();
  });

  it('탭에서 로그인하면 누른 탭이 열리고, 로그아웃한 뒤 다시 로그인해도 열린다', async () => {
    const app = await open('/');
    const login = async () => {
      await screen.findByLabelText('비밀번호');
      await type('이메일', 'gachi@example.com');
      await type('비밀번호', 'Gachi-2026!');
      await press('로그인');
    };
    await pressTab('내 정보');
    await login();
    expect(await screen.findByText('김가치')).toBeTruthy();
    expect(app.getPathname()).toBe('/me');

    await press('로그아웃');
    await press('닫기');
    expect(app.getPathname()).toBe('/me');
    await press('로그아웃');
    const buttons = screen.getAllByRole('button', { name: '로그아웃' });
    await fireEvent.press(buttons[buttons.length - 1]);
    await waitFor(() => expect(app.getPathname()).toBe('/'));
    expect(await readTokens()).toBeNull();

    await pressTab('내 정보');
    await waitFor(() => expect(app.getPathname()).toBe('/login'));
    await login();
    expect(await screen.findByText('김가치')).toBeTruthy();
    await fireEvent.press(screen.getByRole('link', { name: /^김가치/ }));
    await waitFor(() => expect(app.getPathname()).toBe('/me/edit'));
    expect(await screen.findByText('이름·연락처 바꾸기')).toBeTruthy();
  });

  it.each(['/me', '/me/edit', '/bookings'])('%s를 바로 열어도 로그인 화면을 거치고, 뒤로 가면 홈이다', async (path) => {
    const app = await open(path);
    await waitFor(() => expect(app.getPathname()).toBe('/login'));
    expect(app.getSearchParams()).toEqual({ next: path });
    await press('뒤로 가기');
    await waitFor(() => expect(app.getPathname()).toBe('/'));
    expect(await screen.findByText('홈 내용')).toBeTruthy();
  });

  describe('005 C-14: 호스트 안내', () => {
    const application = (state: string, more = {}) => () =>
      ok({ state, content: null, requestedAt: null, rejectReason: null, ...more });
    const APPLICATION = 'GET /api/me/host-application';

    beforeEach(() => saveTokens(TOKENS));

    it('입점 신청을 웹 브라우저로 연다', async () => {
      const openURL = jest.spyOn(Linking, 'openURL').mockResolvedValueOnce().mockRejectedValueOnce(new Error());
      answers[APPLICATION] = application('NONE');
      await open('/me');
      const link = await screen.findByRole('link', { name: /호스트 입점 신청/ });
      await fireEvent.press(link);
      // 로그인 정보를 주소에 싣지 않는다
      expect(openURL).toHaveBeenCalledWith('http://localhost:3000/me/host-application');
      expect(screen.queryByText('웹 브라우저를 열지 못했어요.')).toBeNull();

      await fireEvent.press(link);
      expect(await screen.findByText('웹 브라우저를 열지 못했어요.')).toBeTruthy();
      openURL.mockRestore();
    });

    it('브라우저에서 신청하고 앱으로 돌아오면 심사 중으로 바뀐다', async () => {
      // 테스트 환경의 AppState는 이미 가짜라, 등록된 함수를 직접 부름
      const listen = jest.mocked(AppState.addEventListener).mockClear();
      answers[APPLICATION] = application('NONE');
      await open('/me');
      expect(await screen.findByText('웹 브라우저에서 열려요')).toBeTruthy();

      answers[APPLICATION] = application('PENDING', { requestedAt: '2026-12-20T01:12:00Z' });
      await act(async () => listen.mock.calls.forEach(([, listener]) => listener('active')));
      expect(await screen.findByText('심사 중')).toBeTruthy();
      expect(screen.getByText(/12월 20일.*에 신청했어요\./)).toBeTruthy();
    });

    it('반려되면 사유를 보이고 다시 신청하러 갈 수 있다', async () => {
      answers[APPLICATION] = application('REJECTED', { rejectReason: '소개를 더 적어 주세요.' });
      await open('/me');
      expect(await screen.findByText('사유: 소개를 더 적어 주세요.')).toBeTruthy();
      expect(screen.getByText('반려')).toBeTruthy();
      expect(screen.getByRole('link', { name: /호스트 입점 신청/ })).toBeTruthy();
    });

    it.each([
      ['APPROVED', '활동 중', '호스트 센터는 PC 웹에서 쓸 수 있어요.'],
      ['SUSPENDED', '활동 정지', '정지 사유는 PC 웹의 호스트 센터에서 볼 수 있어요.'],
    ])('%s이면 호스트 센터를 PC 웹에서 쓴다고 알리기만 한다', async (state, label, guide) => {
      answers[APPLICATION] = application(state);
      await open('/me');
      expect(await screen.findByText(guide)).toBeTruthy();
      expect(screen.getByText(label)).toBeTruthy();
      expect(screen.queryByRole('link', { name: /호스트/ })).toBeNull();
    });

    it('상태를 받지 못해도 입점 신청으로 갈 수 있다', async () => {
      answers[APPLICATION] = () => fail(503, 'SERVICE_UNAVAILABLE');
      await open('/me');
      expect(await screen.findByText('김가치')).toBeTruthy();
      expect(screen.getByRole('link', { name: /호스트 입점 신청/ })).toBeTruthy();
    });
  });

  it('004 C-17: 톱니바퀴로 설정을 열어 화면 모드와 약관을 본다', async () => {
    const app = await open('/');
    await screen.findByText('홈 내용');
    await press('설정');
    await waitFor(() => expect(app.getPathname()).toBe('/settings'));
    expect(await screen.findByText('화면 모드')).toBeTruthy();
    await fireEvent.press(screen.getByRole('link', { name: '약관 및 개인정보' }));
    await waitFor(() => expect(app.getPathname()).toBe('/terms/service'));
  });
});

describe('C-18 회원 정보 수정', () => {
  beforeEach(() => saveTokens(TOKENS));

  it('001 FR-012: 고치던 양식을 접거나 다른 양식을 열면 묻는다', async () => {
    await open('/me/edit');
    await screen.findByText('010-1234-5678');
    await press('이름·연락처 바꾸기');
    await type('이름, 필수', '박가치');
    await press('비밀번호 바꾸기');
    expect(await screen.findByText('이 화면에서 나갈까요?')).toBeTruthy();
    await press('머무르기');
    expect(screen.getByDisplayValue('박가치')).toBeTruthy();
    await press('비밀번호 바꾸기');
    await press('나가기');
    expect(await screen.findByLabelText('현재 비밀번호, 필수')).toBeTruthy();
    expect(screen.queryByDisplayValue('박가치')).toBeNull();
  });

  it('이름을 저장하면 양식을 접고 바뀐 이름을 보인다', async () => {
    answers['PUT /api/me'] = (json) => ok({ ...MEMBER, name: json.name, version: 1 });
    await open('/me/edit');
    await screen.findByText('김가치');
    await press('이름·연락처 바꾸기');
    await type('이름, 필수', '박가치');
    await press('저장');
    expect(await screen.findByText('박가치')).toBeTruthy();
    expect(screen.queryByLabelText('이름, 필수')).toBeNull();
    expect(sentTo('PUT /api/me')).toEqual([{ name: '박가치', phone: '010-1234-5678', version: 0 }]);
  });

  it('006: 공개 프로그램이 있어 탈퇴할 수 없으면 웹 호스트 센터에서 비공개로 바꾸라고 알린다', async () => {
    answers['POST /api/me/withdrawal'] = () =>
      fail(422, 'MEMBER_WITHDRAWAL_BLOCKED', '지금은 탈퇴할 수 없어요.', { reasons: ['PUBLIC_PROGRAM'] });
    await open('/me/edit');
    await screen.findByText('김가치');
    await press('회원 탈퇴');
    const pressLast = () => {
      const buttons = screen.getAllByRole('button', { name: '회원 탈퇴' });
      return fireEvent.press(buttons[buttons.length - 1]);
    };
    await pressLast();
    await screen.findByText(/2099년 1월 1일.*개인정보를 삭제해요/);
    await type("계속하려면 '탈퇴하겠습니다'를 입력해 주세요", '탈퇴하겠습니다');
    await pressLast();

    expect(await screen.findByText(/PC 웹의 호스트 센터에서 먼저 비공개로 바꿔 주세요/)).toBeTruthy();
    expect(await readTokens()).not.toBeNull();
    await press('닫기');
    expect(screen.queryByText(/먼저 비공개로 바꿔 주세요/)).toBeNull();
    expect(screen.getByText('김가치')).toBeTruthy();
  });

  it('008: 활성 예약 때문에 탈퇴할 수 없으면 이유를 모두 보이고 내 예약으로 보낸다', async () => {
    const reasons = ['ACTIVE_BOOKING', 'HOST_ACTIVE_BOOKING'];
    answers['POST /api/me/withdrawal'] = () => fail(422, 'MEMBER_WITHDRAWAL_BLOCKED', '', { reasons });
    const app = await open('/me/edit');
    await screen.findByText('김가치');
    await press('회원 탈퇴');
    const pressLast = () => fireEvent.press(screen.getAllByRole('button', { name: '회원 탈퇴' }).at(-1)!);
    await pressLast();
    await screen.findByText(/2099년 1월 1일.*개인정보를 삭제해요/);
    await type("계속하려면 '탈퇴하겠습니다'를 입력해 주세요", '탈퇴하겠습니다');
    await pressLast();

    expect(await screen.findByText(/^진행 중인 예약이 있어요/)).toBeTruthy();
    expect(screen.getByText(/^호스트로 받은 예약이 남아 있어요/)).toBeTruthy();
    await press('내 예약 보기');
    await waitFor(() => expect(app.getPathname()).toBe('/bookings'));
    expect(await screen.findByText('예정된 예약이 없어요')).toBeTruthy();
  });

  it('004 FR-004: 문구를 입력해야 탈퇴하고, 삭제 예정 시각을 알린 뒤 홈으로 간다', async () => {
    const app = await open('/me/edit');
    await screen.findByText('김가치');
    await press('회원 탈퇴');
    const pressLast = () => {
      const buttons = screen.getAllByRole('button', { name: '회원 탈퇴' });
      return fireEvent.press(buttons[buttons.length - 1]);
    };
    await pressLast();
    await screen.findByText(/2099년 1월 1일.*개인정보를 삭제해요/);
    const phrase = "계속하려면 '탈퇴하겠습니다'를 입력해 주세요";
    await type(phrase, '탈퇴');
    await pressLast();
    expect(sentTo('POST /api/me/withdrawal')).toEqual([]);

    await type(phrase, ' 탈퇴하겠습니다 ');
    await pressLast();
    expect(await screen.findByText('탈퇴했어요')).toBeTruthy();
    expect(screen.getByText(/^2099년 1월 1일.*탈퇴를 철회할 수 있어요/)).toBeTruthy();
    expect(screen.queryByText('김가치')).toBeNull();
    expect(await readTokens()).toBeNull();
    expect(app.getPathname()).toBe('/me/edit');
    await press('닫기');
    await waitFor(() => expect(app.getPathname()).toBe('/'));
  });

  describe('001 FR-009: 고치던 중 로그인이 만료되면', () => {
    const OTHER = { id: 2, email: 'other@example.com', name: '이다른', phone: '01099998888', host: false, version: 0 };

    /** 이름을 고치고 저장하다 만료되어 로그인 화면이 열린 상태 */
    const expireWhileEditing = async () => {
      answers['PUT /api/me'] = () => fail(401, 'UNAUTHENTICATED');
      answers['POST /api/auth/refresh'] = () => fail(401, 'UNAUTHENTICATED');
      const app = await open('/me/edit');
      await screen.findByText('010-1234-5678');
      await press('이름·연락처 바꾸기');
      await type('이름, 필수', '박가치');
      await press('저장');
      await waitFor(() => expect(app.getPathname()).toBe('/login'));
      expect(await readTokens()).toBeNull();
      return app;
    };
    /** 내 정보의 답을 붙잡아 둔다. 바로 답하면 데이터가 빈 동안의 화면이 그려지지 않아 문제가 드러나지 않는다 */
    const holdMember = () => {
      const waiting: ((value: unknown) => void)[] = [];
      answers['GET /api/me'] = () => new Promise((resolve) => waiting.push(resolve));
      return async (member: typeof MEMBER) => {
        await waitFor(() => expect(waiting).not.toEqual([]));
        // 빈 데이터가 화면에 반영될 틈
        await act(() => jest.advanceTimersByTimeAsync(50));
        answers['GET /api/me'] = () => ok(member);
        await act(async () => waiting.forEach((resolve) => resolve(ok(member))));
      };
    };
    const login = async (email: string) => {
      await screen.findByLabelText('비밀번호');
      await type('이메일', email);
      await type('비밀번호', 'Gachi-2026!');
      await press('로그인');
    };

    it('같은 회원으로 다시 로그인했을 때 입력이 남고 저장할 수 있다', async () => {
      const app = await expireWhileEditing();
      const answer = holdMember();
      // 서버는 대소문자를 가리지 않음
      await login('Gachi@Example.com');
      await waitFor(() => expect(app.getPathname()).toBe('/me/edit'));
      await answer(MEMBER);
      expect(await screen.findByDisplayValue('박가치')).toBeTruthy();

      answers['PUT /api/me'] = (json) => ok({ ...MEMBER, name: json.name, version: 1 });
      await press('저장');
      expect(await screen.findByText('박가치')).toBeTruthy();
      expect(screen.queryByLabelText('이름, 필수')).toBeNull();
    });

    it('다른 회원으로 로그인했을 때 앞사람의 데이터와 입력이 보이지 않는다', async () => {
      const app = await expireWhileEditing();
      const answer = holdMember();
      await login(OTHER.email);
      await waitFor(() => expect(app.getPathname()).toBe('/me/edit'));
      const expectNoTrace = () => {
        expect(screen.queryByDisplayValue('박가치')).toBeNull();
        expect(screen.queryByText('김가치')).toBeNull();
        expect(screen.queryByText(MEMBER.email)).toBeNull();
        expect(screen.queryByText('010-1234-5678')).toBeNull();
      };
      // 누가 로그인했는지 알기 전에도 보이지 않아야 함
      expectNoTrace();
      await answer(OTHER);
      expect(await screen.findByText('이다른')).toBeTruthy();
      expectNoTrace();
      await press('이름·연락처 바꾸기');
      expect(screen.getByDisplayValue('이다른')).toBeTruthy();
    });
  });
});
