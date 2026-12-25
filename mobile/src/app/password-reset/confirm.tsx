import { ApiClientError } from '@gachibook/shared';
import { newPassword, PASSWORD_HINT, PASSWORD_MISMATCH, passwordConfirm } from '@gachibook/shared/member';
import { useQueryClient } from '@tanstack/react-query';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { z } from 'zod';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { useToast } from '@/components/feedback/Toast';
import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { Centered } from '@/components/layout/Centered';
import { Screen } from '@/components/layout/Screen';
import { Skeleton } from '@/components/list/Skeleton';
import { FormHeading } from '@/components/member/FormHeading';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { endLogin, readMember } from '@/lib/member/session';

const API = '/api/auth/password-resets';

const schema = z
  .object({ newPassword, newPasswordConfirm: passwordConfirm })
  .refine((values) => values.newPassword === values.newPasswordConfirm, {
    path: ['newPasswordConfirm'],
    message: PASSWORD_MISMATCH,
  });

/** C-10 새 비밀번호 설정 (004 FR-002) */
export default function PasswordResetConfirmScreen() {
  // 링크의 # 뒤를 Expo Router가 이 이름으로 넘김 (004 research R5)
  const { '#': fragment = '' } = useLocalSearchParams<{ '#'?: string }>();
  const token = new URLSearchParams(fragment).get('token');
  return (
    <Screen title="새 비밀번호">
      {token ? <Confirm key={token} token={token} /> : <InvalidLink />}
    </Screen>
  );
}

const isInvalidLink = (error: unknown) => error instanceof ApiClientError && error.code === 'PASSWORD_RESET_LINK_INVALID';

function Confirm({ token }: { token: string }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const toast = useToast();
  // 토큰이 서버 데이터 캐시에 남지 않게 useQuery를 쓰지 않음 (004 screens 2장)
  const [checked, setChecked] = useState<{ error: unknown } | null>(null);

  const check = useCallback(
    () =>
      apiFetch(`${API}/verify`, { method: 'POST', json: { token } }).then(
        () => setChecked({ error: null }),
        (error: unknown) => setChecked({ error }),
      ),
    [token],
  );
  useEffect(() => void check(), [check]);

  if (checked === null) {
    return <Skeleton count={1} />;
  }
  if (isInvalidLink(checked.error)) {
    return <InvalidLink />;
  }
  if (checked.error !== null) {
    return (
      <ErrorScreen
        error={checked.error}
        onRetry={() => {
          setChecked(null);
          void check();
        }}
      />
    );
  }
  return (
    <Centered>
      <FormHeading center title="새 비밀번호를 정해 주세요" description="바꾸면 모든 기기에서 로그아웃돼요." />
      <AppForm
        embedded
        schema={schema}
        defaultValues={{ newPassword: '', newPasswordConfirm: '' }}
        submitLabel="비밀번호 바꾸기"
        warnOnLeave={false}
        onSubmit={async (values) => {
          try {
            await apiFetch(`${API}/confirm`, { method: 'POST', json: { token, newPassword: values.newPassword } });
          } catch (error) {
            if (isInvalidLink(error)) {
              setChecked({ error });
              return NOT_SAVED;
            }
            throw error;
          }
          // 이 기기의 로그인도 끝났는지 확인. 다른 계정으로 로그인해 두었으면 그대로 둠
          const stillLoggedIn = await readMember().catch(() => true);
          if (!stillLoggedIn) {
            await endLogin(queryClient);
          }
          router.dismissTo('/login');
          toast.success('비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요.');
        }}
      >
        <TextField
          name="newPassword"
          label="새 비밀번호"
          secureTextEntry
          autoCapitalize="none"
          autoComplete="new-password"
          required
          hint={PASSWORD_HINT}
        />
        <TextField
          name="newPasswordConfirm"
          label="새 비밀번호 확인"
          secureTextEntry
          autoCapitalize="none"
          autoComplete="new-password"
          required
        />
      </AppForm>
    </Centered>
  );
}

function InvalidLink() {
  const router = useRouter();
  return (
    <Centered>
      <FormHeading
        center
        title="이 링크는 쓸 수 없어요"
        description="링크가 만료되었거나 이미 쓰였어요. 재설정 메일을 다시 요청해 주세요."
      />
      <Button variant="primary" onPress={() => router.dismissTo('/password-reset')}>
        재설정 메일 다시 요청
      </Button>
    </Centered>
  );
}
