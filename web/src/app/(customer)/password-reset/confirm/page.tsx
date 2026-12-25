'use client';

import { ApiClientError } from '@gachibook/shared';
import { newPassword, PASSWORD_HINT, PASSWORD_MISMATCH, passwordConfirm } from '@gachibook/shared/member';
import { useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useCallback, useEffect, useState, useSyncExternalStore } from 'react';
import { z } from 'zod';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { useToast } from '@/components/feedback/Toast';
import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { Skeleton } from '@/components/list/Skeleton';
import { AccountPanel } from '@/components/member/AccountPanel';
import { FormHeading } from '@/components/member/FormHeading';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';

const API = '/api/auth/password-resets';

const schema = z
  .object({ newPassword, newPasswordConfirm: passwordConfirm })
  .refine((values) => values.newPassword === values.newPasswordConfirm, {
    path: ['newPasswordConfirm'],
    message: PASSWORD_MISMATCH,
  });

const subscribeHash = (onChange: () => void) => {
  window.addEventListener('hashchange', onChange);
  return () => window.removeEventListener('hashchange', onChange);
};
const readToken = () => new URLSearchParams(window.location.hash.slice(1)).get('token') ?? '';

/** C-10 새 비밀번호 설정 (004 FR-002) */
export default function Page() {
  // 서버는 # 뒤를 받지 않으므로 브라우저에서만 읽음
  const token = useSyncExternalStore(subscribeHash, readToken, () => null);
  return (
    <AccountPanel centered title="새 비밀번호">
      {token === null ? <Skeleton count={1} /> : token === '' ? <InvalidLink /> : <Confirm key={token} token={token} />}
    </AccountPanel>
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
    <>
      <FormHeading
        title="새 비밀번호를 정해 주세요"
        description="바꾸면 모든 기기에서 로그아웃돼요."
        className="max-md:text-center"
      />
      <AppForm
        schema={schema}
        defaultValues={{ newPassword: '', newPasswordConfirm: '' }}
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
          // 이 브라우저의 로그인도 끝났으므로 전에 읽은 로그인 상태를 지움
          queryClient.removeQueries();
          router.replace('/login');
          toast.success('비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요.');
        }}
      >
        <TextField
          name="newPassword"
          label="새 비밀번호"
          type="password"
          autoComplete="new-password"
          required
          hint={PASSWORD_HINT}
        />
        <TextField
          name="newPasswordConfirm"
          label="새 비밀번호 확인"
          type="password"
          autoComplete="new-password"
          required
        />
        <SubmitButton>비밀번호 바꾸기</SubmitButton>
      </AppForm>
    </>
  );
}

function InvalidLink() {
  return (
    <div className="flex flex-col gap-5">
      <div className="max-md:text-center">
        <h2 className="text-title">이 링크는 쓸 수 없어요</h2>
        <p className="mt-2 text-text-muted">링크가 만료되었거나 이미 쓰였어요. 재설정 메일을 다시 요청해 주세요.</p>
      </div>
      <ButtonLink variant="primary" href="/password-reset">
        재설정 메일 다시 요청
      </ButtonLink>
    </div>
  );
}
