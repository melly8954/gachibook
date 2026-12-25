import type { components } from '@gachibook/api-types';
import { ApiClientError, retryAfterSeconds } from '@gachibook/shared';
import { remainingTime } from '@gachibook/shared/member';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { useFormContext } from 'react-hook-form';
import { View } from 'react-native';

import { TextField } from '@/components/form/fields';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { useWithNext } from '@/lib/member/useEnter';
import { useMailLimit } from '@/lib/member/useMailLimit';
import { useSecondsLeft } from '@/lib/useSecondsLeft';

type EmailCodeSent = components['schemas']['EmailCodeSent'];
type EmailVerified = components['schemas']['EmailVerified'];

export type EmailStatus = {
  /** 인증을 마치면 받는 토큰. 가입할 때 함께 보낸다 */
  token: string | null;
  error?: string;
  /** 이미 계정이 있어 로그인하면 되는 이메일 */
  canLogin?: boolean;
};

export const NOT_VERIFIED: EmailStatus = { token: null };

const CODE_LENGTH = 6;

const clock = (seconds: number) =>
  [Math.floor(seconds / 60), seconds % 60].map((part) => String(part).padStart(2, '0')).join(':');

/** 이메일과 인증 코드. 이메일을 고치면 처음부터 다시 인증한다 (004 C-08) */
export function EmailVerification({
  status,
  onChange,
}: {
  status: EmailStatus;
  onChange: (status: EmailStatus) => void;
}) {
  const form = useFormContext<{ email: string; code: string }>();
  const showActionError = useActionError();
  const router = useRouter();
  const withNext = useWithNext();
  const mail = useMailLimit();
  const [codeUntil, setCodeUntil] = useState<number | null>(null);
  const [codeError, setCodeError] = useState<string>();
  const [working, setWorking] = useState<'send' | 'verify' | null>(null);
  const codeSeconds = useSecondsLeft(codeUntil);

  const verified = status.token !== null;
  const waitingCode = codeUntil !== null && !verified;

  const forgetCode = () => {
    form.setValue('code', '');
    setCodeUntil(null);
    setCodeError(undefined);
  };

  /** 답을 기다리는 동안 이메일을 고쳤으면 그 답은 버린다 */
  const isCurrent = (email: string) => form.getValues('email').trim() === email;

  const sendCode = async () => {
    if (!(await form.trigger('email', { shouldFocus: true }))) {
      return;
    }
    const email = form.getValues('email').trim();
    setWorking('send');
    try {
      const sent = await apiFetch<EmailCodeSent>('/api/auth/email-codes', { method: 'POST', json: { email } });
      if (isCurrent(email)) {
        forgetCode();
        onChange(NOT_VERIFIED);
        setCodeUntil(Date.now() + sent.expiresInSeconds * 1000);
        mail.wait(sent.resendAfterSeconds);
      }
    } catch (error) {
      const seconds = retryAfterSeconds(error);
      const fieldError = error instanceof ApiClientError ? error.fieldErrors?.[0]?.message : undefined;
      if (!isCurrent(email)) {
        return;
      }
      if (seconds !== null) {
        mail.wait(seconds, true);
      } else if (fieldError) {
        onChange({ ...NOT_VERIFIED, error: fieldError });
      } else {
        showActionError(error);
      }
    } finally {
      setWorking(null);
    }
  };

  const verify = async (code: string) => {
    const email = form.getValues('email').trim();
    setWorking('verify');
    try {
      const { verificationToken } = await apiFetch<EmailVerified>('/api/auth/email-codes/verify', {
        method: 'POST',
        json: { email, code },
      });
      if (isCurrent(email)) {
        forgetCode();
        onChange({ token: verificationToken });
      }
    } catch (error) {
      if (!isCurrent(email)) {
        return;
      }
      switch (error instanceof ApiClientError ? error.code : null) {
        case 'SIGNUP_CODE_INVALID':
          setCodeError((error as ApiClientError).message);
          break;
        case 'SIGNUP_EMAIL_TAKEN':
        case 'SIGNUP_WITHDRAWAL_PENDING':
          forgetCode();
          onChange({ ...NOT_VERIFIED, error: (error as ApiClientError).message, canLogin: true });
          break;
        default:
          showActionError(error);
      }
    } finally {
      setWorking(null);
    }
  };

  const emailHint = verified
    ? '이메일을 인증했어요.'
    : waitingCode
      ? '인증 코드를 보냈어요. 메일함을 확인해 주세요.'
      : undefined;

  return (
    <>
      <View className="items-start gap-1">
        <View className="w-full">
          <TextField
            name="email"
            label="이메일"
            keyboardType="email-address"
            autoCapitalize="none"
            autoCorrect={false}
            autoComplete="email"
            required
            error={status.error ?? mail.message}
            hint={emailHint}
            onChangeText={() => {
              forgetCode();
              mail.reset();
              onChange(NOT_VERIFIED);
            }}
            action={
              !verified && (
                <Button
                  onPress={() => void sendCode()}
                  loading={working === 'send'}
                  disabled={mail.seconds > 0 || working === 'verify'}
                >
                  {mail.seconds > 0
                    ? `다시 받기 (${remainingTime(mail.seconds)})`
                    : waitingCode
                      ? '코드 다시 받기'
                      : '코드 받기'}
                </Button>
              )
            }
          />
        </View>
        {status.canLogin && (
          <Button variant="text" className="-ml-5" onPress={() => router.dismissTo(withNext('/login'))}>
            로그인하러 가기
          </Button>
        )}
      </View>
      {waitingCode && (
        <TextField
          name="code"
          label="인증 코드"
          keyboardType="number-pad"
          autoComplete="one-time-code"
          maxLength={CODE_LENGTH}
          required
          error={codeError}
          hint={codeSeconds > 0 ? `남은 시간 ${clock(codeSeconds)}` : '시간이 지났어요. 코드를 다시 받아 주세요.'}
          onChangeText={(text) => {
            const code = text.trim();
            setCodeError(undefined);
            if (/^\d{6}$/.test(code)) {
              void verify(code);
            }
          }}
        />
      )}
    </>
  );
}
