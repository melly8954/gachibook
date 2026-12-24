'use client';

import type { components } from '@gachibook/api-types';
import { errorKind } from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter, useSearchParams } from 'next/navigation';
import { QRCodeSVG } from 'qrcode.react';
import { Suspense, useEffect } from 'react';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { FORM_TOP, withRetryTime } from '@/lib/admin/loginErrors';
import { AUTH_API, readStage, sendStep, stageOf, stageUrl, type LoginStage } from '@/lib/admin/session';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { useArea } from '@/lib/area/AreaProvider';
import { asFieldError } from '@/lib/form/asFieldError';

type OtpEnrollment = components['schemas']['OtpEnrollmentResponse'];

/** 로그인하지 않았거나 처음부터 다시 하는 상태 */
type Step = LoginStage | 'NONE';
type StepProps = { onStep: (step: Step) => void };

const STEP_QUERY_KEY = ['login-step'];

const passwordSchema = z.object({
  email: z.string().trim().min(1, '이메일을 입력하십시오.'),
  password: z.string().min(1, '비밀번호를 입력하십시오.'),
});
const codeSchema = z.object({
  code: z
    .string()
    .trim()
    .regex(/^\d{6}$/, '인증 코드 6자리를 입력하십시오.'),
});

/** A-01 로그인 (002 FR-004, FR-005) */
export default function Page() {
  return (
    <main className="flex min-h-screen items-center justify-center bg-surface px-4 py-12">
      <Suspense>
        <Login />
      </Suspense>
    </main>
  );
}

function Login() {
  const router = useRouter();
  const next = useSearchParams().get('next');
  const queryClient = useQueryClient();
  const query = useQuery({
    queryKey: STEP_QUERY_KEY,
    queryFn: () =>
      readStage().catch((error: unknown): Step => {
        if (errorKind(error) === 'login') {
          return 'NONE';
        }
        throw error;
      }),
    gcTime: 0,
  });
  const step = query.data;
  const onStep = (value: Step) => queryClient.setQueryData<Step>(STEP_QUERY_KEY, value);
  const leaving = step === 'ACTIVE' || step === 'PASSWORD_CHANGE_REQUIRED';

  useEffect(() => {
    if (leaving) {
      // 앞서 로그인했던 사람의 데이터가 보이지 않게 지움
      queryClient.removeQueries({ predicate: ({ queryKey }) => queryKey[0] !== STEP_QUERY_KEY[0] });
      router.replace(stageUrl(step, next));
    }
  }, [leaving, step, next, router, queryClient]);

  return (
    <QueryView query={query}>
      {(current) => {
        switch (current) {
          case 'NONE':
            return <PasswordStep onStep={onStep} />;
          case 'OTP_REQUIRED':
            return <CodeStep onStep={onStep} />;
          case 'OTP_ENROLLMENT_REQUIRED':
            return <EnrollmentStep onStep={onStep} />;
          default:
            return null;
        }
      }}
    </QueryView>
  );
}

function PasswordStep({ onStep }: StepProps) {
  return (
    <Panel title="로그인">
      <AppForm
        schema={passwordSchema}
        defaultValues={{ email: '', password: '' }}
        warnOnLeave={false}
        onSubmit={async (values) => {
          try {
            onStep(await sendStep('/login', values));
          } catch (error) {
            throw asFieldError(
              withRetryTime(error),
              ['LOGIN_FAILED', 'OPERATOR_INACTIVE', 'OPERATOR_TEMP_PASSWORD_EXPIRED'],
              FORM_TOP,
            );
          }
        }}
      >
        <TextField name="email" label="이메일" type="email" autoComplete="username" autoFocus />
        <TextField name="password" label="비밀번호" type="password" autoComplete="current-password" />
        <SubmitButton>다음</SubmitButton>
      </AppForm>
      <Hint>로그인 유지는 제공하지 않습니다. 일정 시간 쓰지 않으면 자동으로 로그아웃됩니다.</Hint>
    </Panel>
  );
}

function CodeStep({ onStep }: StepProps) {
  return (
    <Panel title="인증 앱 코드 입력" caption="2단계 인증">
      <p className="text-text-muted">인증 앱에 표시된 6자리 코드를 입력하십시오.</p>
      <CodeForm path="/otp" submitLabel="로그인" onStep={onStep} />
      <Hint>인증 앱을 잃어버렸다면 최고 관리자에게 OTP 등록 초기화를 요청하십시오.</Hint>
      <RestartButton onStep={onStep} />
    </Panel>
  );
}

function EnrollmentStep({ onStep }: StepProps) {
  const query = useQuery({
    queryKey: ['otp-enrollment'],
    queryFn: async () => {
      try {
        return await apiFetch<OtpEnrollment>(`${AUTH_API}/otp-enrollment`, { method: 'POST' });
      } catch (error) {
        // 다른 탭에서 이미 등록했거나 로그인이 끝났으면 맞는 단계로 옮김
        const step = errorKind(error) === 'login' ? 'NONE' : stageOf(error);
        if (step) {
          onStep(step);
        }
        throw error;
      }
    },
    // 부를 때마다 새 키가 나오므로 화면이 열릴 때 한 번만 받고, 화면을 떠나면 지움
    staleTime: Infinity,
    gcTime: 0,
  });
  return (
    <Panel title="인증 앱 등록" caption="2단계 인증">
      <p className="text-text-muted">인증 앱으로 QR 코드를 읽은 뒤, 앱에 표시된 6자리 코드를 입력하십시오.</p>
      <QueryView query={query}>
        {({ otpauthUri, manualKey }) => (
          <>
            <div className="self-center rounded-admin-card border border-divider bg-white p-4">
              <QRCodeSVG value={otpauthUri} size={176} role="img" title="QR 코드" />
            </div>
            <div>
              <p className="font-bold">직접 입력할 키</p>
              <p data-testid="otp-manual-key" className="mt-1 font-mono break-all select-all">
                {manualKey}
              </p>
            </div>
            <CodeForm path="/otp-enrollment/confirm" submitLabel="등록" onStep={onStep} />
          </>
        )}
      </QueryView>
      <RestartButton onStep={onStep} />
    </Panel>
  );
}

function CodeForm({ path, submitLabel, onStep }: StepProps & { path: string; submitLabel: string }) {
  const toast = useToast();
  return (
    <AppForm
      schema={codeSchema}
      defaultValues={{ code: '' }}
      warnOnLeave={false}
      onSubmit={async (values) => {
        try {
          onStep(await sendStep(path, values));
        } catch (error) {
          if (errorKind(error) === 'login') {
            toast.error('로그인할 수 있는 시간이 지났습니다. 다시 로그인하십시오.');
            onStep('NONE');
            return;
          }
          throw asFieldError(withRetryTime(error), 'OPERATOR_OTP_INVALID', 'code');
        }
      }}
    >
      <TextField name="code" label="인증 코드" inputMode="numeric" autoComplete="one-time-code" maxLength={6} autoFocus />
      <SubmitButton>{submitLabel}</SubmitButton>
    </AppForm>
  );
}

function RestartButton({ onStep }: StepProps) {
  const showActionError = useActionError();
  const restart = async () => {
    try {
      await apiFetch(`${AUTH_API}/logout`, { method: 'POST' });
      onStep('NONE');
    } catch (error) {
      showActionError(error);
    }
  };
  return (
    <Button
      variant="text"
      // 빈 코드 칸이 초점을 잃으면 오류 문구가 끼어들며 버튼이 밀려 클릭이 사라지므로, 초점을 옮기지 않음
      onMouseDown={(event) => event.preventDefault()}
      onClick={() => void restart()}
    >
      다른 계정으로 로그인
    </Button>
  );
}

function Panel({ title, caption, children }: { title: string; caption?: string; children: React.ReactNode }) {
  const { name } = useArea();
  return (
    <section className="flex w-full max-w-[400px] flex-col gap-5 rounded-admin-card border border-divider bg-card p-8">
      <p className="flex items-center gap-2 font-bold">
        <span aria-hidden className="size-7 rounded-admin-control bg-primary-fill" />
        {name}
      </p>
      <div>
        {caption && <p className="text-admin-caption text-text-muted">{caption}</p>}
        <h1 className="text-admin-title">{title}</h1>
      </div>
      {children}
    </section>
  );
}

function Hint({ children }: { children: React.ReactNode }) {
  return <p className="text-admin-caption text-text-muted">{children}</p>;
}
