import type { components } from '@gachibook/api-types';
import { ApiClientError, asFieldError, FORM_TOP, formatDateTime } from '@gachibook/shared';
import { withRetryTime } from '@gachibook/shared/member';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { z } from 'zod';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { Centered } from '@/components/layout/Centered';
import { Screen } from '@/components/layout/Screen';
import { GuestOnly } from '@/components/member/GuestOnly';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { saveLogin } from '@/lib/member/session';
import { useEnter, useWithNext } from '@/lib/member/useEnter';

type LoginResponse = components['schemas']['LoginResponse'];

const schema = z.object({
  email: z.string().trim().min(1, '이메일을 입력해 주세요.'),
  password: z.string().min(1, '비밀번호를 입력해 주세요.'),
});
type Values = z.infer<typeof schema>;

/** 탈퇴 유예 중인 계정. 철회할 때 다시 보낼 입력을 창이 열린 동안만 들고 있는다 */
type Pending = { values: Values; deletionScheduledAt: string };

// 앱은 로그아웃할 때까지 로그인을 유지하므로 고르지 않는다 (004 C-07)
const toJson = (values: Values) => ({ ...values, remember: true });

/** C-07 로그인 (004 FR-001, FR-004) */
export default function LoginScreen() {
  return (
    <Screen bare title="로그인">
      <GuestOnly>
        <Login />
      </GuestOnly>
    </Screen>
  );
}

function Login() {
  const router = useRouter();
  const enter = useEnter();
  const withNext = useWithNext();
  const [pending, setPending] = useState<Pending | null>(null);
  return (
    <Centered>
      <View className="pb-3">
        <AppText variant="display" tone="primary" className="text-center">
          가치북
        </AppText>
        <AppText tone="muted" className="text-center">
          같이 찾고, 가치 있게 예약해요
        </AppText>
      </View>
      <AppForm
        embedded
        schema={schema}
        defaultValues={{ email: '', password: '' }}
        submitLabel="로그인"
        warnOnLeave={false}
        onSubmit={async (values) => {
          try {
            await saveLogin(await apiFetch<LoginResponse>('/api/auth/login', { method: 'POST', json: toJson(values) }));
          } catch (error) {
            if (error instanceof ApiClientError && error.code === 'MEMBER_WITHDRAWAL_PENDING') {
              const { deletionScheduledAt } = error.details as { deletionScheduledAt: string };
              setPending({ values, deletionScheduledAt });
              return NOT_SAVED;
            }
            throw asFieldError(withRetryTime(error), 'LOGIN_FAILED', FORM_TOP);
          }
          enter(values.email);
        }}
      >
        <TextField
          name="email"
          label="이메일"
          keyboardType="email-address"
          autoCapitalize="none"
          autoCorrect={false}
          autoComplete="email"
        />
        <TextField
          name="password"
          label="비밀번호"
          secureTextEntry
          autoCapitalize="none"
          autoComplete="current-password"
          hint="로그아웃할 때까지 로그인이 유지돼요."
        />
      </AppForm>
      <View className="flex-row items-center justify-center">
        <Button variant="text" onPress={() => router.push(withNext('/password-reset'))}>
          비밀번호 재설정
        </Button>
        <View className="h-4 border-l border-divider" />
        <Button variant="text" onPress={() => router.push(withNext('/signup'))}>
          회원가입
        </Button>
      </View>
      <WithdrawalCancelDialog pending={pending} onClose={() => setPending(null)} />
    </Centered>
  );
}

/** 탈퇴를 철회할지 묻는 창. 닫으면 로그인하지 않고 남는다 */
function WithdrawalCancelDialog({ pending, onClose }: { pending: Pending | null; onClose: () => void }) {
  const enter = useEnter();
  const showActionError = useActionError();
  const [sending, setSending] = useState(false);

  const cancelWithdrawal = async ({ values }: Pending) => {
    setSending(true);
    try {
      const json = toJson(values);
      await saveLogin(await apiFetch<LoginResponse>('/api/auth/withdrawal-cancellation', { method: 'POST', json }));
      onClose();
      enter(values.email);
    } catch (error) {
      // 짧은 안내는 열린 창 뒤에 가려지므로 창을 닫고 알림
      onClose();
      showActionError(error);
    } finally {
      setSending(false);
    }
  };

  return (
    <ConfirmDialog
      open={pending !== null}
      title="탈퇴를 철회할까요?"
      body={
        pending
          ? `탈퇴 처리 중인 계정이에요. ${formatDateTime(pending.deletionScheduledAt)}에 개인정보가 삭제될 예정이에요. 탈퇴를 철회하면 바로 로그인돼요.`
          : undefined
      }
      confirmLabel="탈퇴 철회"
      confirmVariant="primary"
      pending={sending}
      onConfirm={() => pending && void cancelWithdrawal(pending)}
      onClose={onClose}
    />
  );
}
