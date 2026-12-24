import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { AreaProviders } from '@/components/layout/AreaProviders';

import { SignupForm } from './SignupForm';

const router = vi.hoisted(() => ({ replace: vi.fn(), push: vi.fn() }));
vi.mock('next/navigation', () => ({
  useRouter: () => router,
  useSearchParams: () => new URLSearchParams('next=/me'),
}));

const response = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });
const ok = (data: unknown) => response(200, { success: true, data, error: null });
const fail = (status: number, code: string, message: string) =>
  response(status, {
    success: false,
    data: null,
    error: { code, message, fieldErrors: null, details: null, traceId: '' },
  });

let termsId: number;
let signupAnswers: (() => Response)[];
const signups: Record<string, unknown>[] = [];

beforeEach(() => {
  // jsdom에는 창을 여닫는 기능이 없음
  HTMLDialogElement.prototype.showModal ??= vi.fn();
  termsId = 1;
  signupAnswers = [];
  signups.length = 0;
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init: RequestInit) => {
      switch (path) {
        case '/api/terms/TERMS_OF_SERVICE':
          return ok({ current: { id: termsId } });
        case '/api/terms/PRIVACY_CONSENT':
          return ok({ current: { id: termsId + 100 } });
        case '/api/auth/email-codes':
          return ok({ expiresInSeconds: 600, resendAfterSeconds: 60 });
        case '/api/auth/email-codes/verify':
          return ok({ verificationToken: `token-${signups.length}`, expiresInSeconds: 1800 });
        default:
          signups.push(JSON.parse(init.body as string));
          return signupAnswers.shift()?.() ?? ok({ tokens: null });
      }
    }),
  );
});

afterEach(() => {
  cleanup();
  router.replace.mockClear();
  vi.unstubAllGlobals();
});

const field = (label: string) => screen.getByLabelText<HTMLInputElement>(label, { exact: false, selector: 'input' });
const exactField = (name: string) => document.querySelector<HTMLInputElement>(`input[name="${name}"]`)!;
const type = (name: string, value: string) => fireEvent.change(exactField(name), { target: { value } });
const submit = () => fireEvent.click(screen.getByRole('button', { name: '가입하기' }));
const CONSENTS = ['ageConfirmed', 'serviceAgreed', 'privacyAgreed'];

async function verifyEmail() {
  fireEvent.click(screen.getByRole('button', { name: /코드 받기|코드 다시 받기/ }));
  fireEvent.change(await screen.findByLabelText(/인증 코드/), { target: { value: '482107' } });
  await screen.findByText('이메일을 인증했어요.');
}

async function fillForm() {
  render(
    <AreaProviders area="customer">
      <SignupForm />
    </AreaProviders>,
  );
  await waitFor(() => field('이메일'));
  type('email', 'gachi@example.com');
  await verifyEmail();
  type('password', 'Gachi-2026!');
  type('passwordConfirm', 'Gachi-2026!');
  type('name', '김가치');
  type('phone', '010-1234-5678');
  CONSENTS.forEach((name) => fireEvent.click(exactField(name)));
}

/** 새로고침하려 할 때 브라우저가 묻는지 여부 */
const asksBeforeLeaving = () => {
  const event = new Event('beforeunload', { cancelable: true });
  window.dispatchEvent(event);
  return event.defaultPrevented;
};

const expectOtherInputsKept = () => {
  expect(exactField('email').value).toBe('gachi@example.com');
  expect(exactField('password').value).toBe('Gachi-2026!');
  expect(exactField('name').value).toBe('김가치');
  expect(exactField('phone').value).toBe('010-1234-5678');
  expect(exactField('ageConfirmed').checked).toBe(true);
};

it('가입하면 동의한 약관의 ID를 보내고 원래 화면으로 간다', async () => {
  await fillForm();
  submit();
  await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/me'));
  expect(signups).toEqual([
    {
      email: 'gachi@example.com',
      verificationToken: 'token-0',
      password: 'Gachi-2026!',
      name: '김가치',
      phone: '010-1234-5678',
      ageConfirmed: true,
      termsOfServiceId: 1,
      privacyConsentId: 101,
    },
  ]);
});

it('약관이 바뀌었으면 두 동의만 풀고, 다시 동의하면 새 약관의 ID를 보낸다', async () => {
  signupAnswers = [() => fail(422, 'TERMS_OUTDATED', '')];
  await fillForm();
  termsId = 2;
  submit();

  await screen.findByText(/약관이 바뀌었어요/);
  expect(exactField('serviceAgreed').checked).toBe(false);
  expect(exactField('privacyAgreed').checked).toBe(false);
  expectOtherInputsKept();
  expect(asksBeforeLeaving()).toBe(true);
  expect(router.replace).not.toHaveBeenCalled();

  fireEvent.click(exactField('serviceAgreed'));
  fireEvent.click(exactField('privacyAgreed'));
  await waitFor(() => expect(screen.getByRole<HTMLButtonElement>('button', { name: '가입하기' }).disabled).toBe(false));
  submit();
  await waitFor(() => expect(router.replace).toHaveBeenCalled());
  expect(signups[1]).toMatchObject({ verificationToken: 'token-0', termsOfServiceId: 2, privacyConsentId: 102 });
});

it('인증 시간이 지났으면 이메일 인증만 다시 받는다', async () => {
  signupAnswers = [() => fail(422, 'SIGNUP_VERIFICATION_EXPIRED', '이메일 인증 시간이 지났어요.')];
  await fillForm();
  submit();

  await screen.findByText('이메일 인증 시간이 지났어요.');
  expectOtherInputsKept();
  expect(exactField('serviceAgreed').checked).toBe(true);
  expect(asksBeforeLeaving()).toBe(true);

  await waitFor(() => expect(screen.queryByText('이메일을 인증했어요.')).toBeNull());
});

it('이메일을 고치면 인증이 풀리고, 인증하지 않으면 가입을 보내지 않는다', async () => {
  await fillForm();
  const input = exactField('email');
  type('email', 'other@example.com');
  // 칸이 새로 만들어지면 치던 중에 초점을 잃음
  expect(exactField('email')).toBe(input);
  expect(screen.queryByText('이메일을 인증했어요.')).toBeNull();
  submit();
  await screen.findByText('이메일 인증을 마쳐 주세요.');
  expect(signups).toEqual([]);
});

it('이미 가입한 이메일이면 next를 들고 로그인 화면으로 가는 수단을 준다', async () => {
  signupAnswers = [() => fail(422, 'SIGNUP_EMAIL_TAKEN', '이미 가입한 이메일이에요.')];
  await fillForm();
  submit();
  await screen.findByText('이미 가입한 이메일이에요.');
  expect(screen.getByRole('link', { name: '로그인하러 가기' }).getAttribute('href')).toBe('/login?next=%2Fme');
});
