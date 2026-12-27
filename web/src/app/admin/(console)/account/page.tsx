'use client';

import { useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { z } from 'zod';

import { useOperatorLogin } from '@/components/admin/AdminConsole';
import { OtpBadge } from '@/components/admin/OperatorBadges';
import { Facts, Panel } from '@/components/admin/Panel';
import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { PageHeader } from '@/components/layout/PageHeader';
import { withRetryTime } from '@/lib/admin/loginErrors';
import { roleNames } from '@/lib/admin/roles';
import { sendStep, stageUrl, type MyAccount } from '@/lib/admin/session';
import { LOGIN_QUERY_KEY } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';

const EMPTY = { currentPassword: '', newPassword: '', newPasswordConfirm: '' };

// 비밀번호 규칙은 서버가 확인하고, 어긴 규칙은 새 비밀번호 칸 아래에 보임
const schema = z
  .object({
    currentPassword: z.string().min(1, '현재 비밀번호를 입력하십시오.'),
    newPassword: z.string().min(1, '새 비밀번호를 입력하십시오.'),
    newPasswordConfirm: z.string().min(1, '새 비밀번호를 한 번 더 입력하십시오.'),
  })
  .refine(({ newPassword, newPasswordConfirm }) => newPassword === newPasswordConfirm, {
    path: ['newPasswordConfirm'],
    message: '새 비밀번호와 다릅니다. 다시 입력하십시오.',
  });
type Values = z.infer<typeof schema>;

/** A-03 내 계정 (002 FR-004, FR-005) */
export default function Page() {
  const login = useOperatorLogin();
  if (!login) {
    return null;
  }
  return login.account ? <Account account={login.account} /> : <TempPasswordChange />;
}

function Account({ account }: { account: MyAccount }) {
  const toast = useToast();
  return (
    <>
      <PageHeader title="내 계정" />
      <div className="flex flex-col gap-5">
        <Panel title="계정 정보">
          <Facts
            items={[
              ['이름', account.name],
              ['이메일', account.email],
              ['역할', roleNames(account.roles)],
              ['2단계 인증', <OtpBadge key="otp" enrolled={account.otpEnrolled} />],
            ]}
          />
        </Panel>
        <Panel title="비밀번호 변경">
          <PasswordForm
            onSubmit={async ({ currentPassword, newPassword }) => {
              await apiFetch('/api/admin/me/password', { method: 'PUT', json: { currentPassword, newPassword } });
              toast.success('비밀번호를 바꾸고 다른 기기의 로그인을 끝냈습니다.');
            }}
          />
        </Panel>
      </div>
    </>
  );
}

/** 임시 비밀번호로 로그인한 계정. 비밀번호 변경과 로그아웃만 보인다 */
function TempPasswordChange() {
  const router = useRouter();
  const queryClient = useQueryClient();
  return (
    <>
      <PageHeader title="내 계정" />
      <Panel title="비밀번호 변경">
        <p className="text-text-muted">임시 비밀번호로 로그인했습니다. 계속하려면 비밀번호를 바꾸십시오.</p>
        <PasswordForm
          warnOnLeave={false}
          onSubmit={async ({ currentPassword, newPassword }) => {
            const stage = await sendStep('/password', { currentPassword, newPassword });
            if (stage === 'ACTIVE') {
              // 뼈대가 전에 읽은 단계를 보고 이 화면으로 되돌리지 않게 먼저 새로 읽음
              await queryClient.refetchQueries({ queryKey: LOGIN_QUERY_KEY });
            }
            router.replace(stageUrl(stage, new URLSearchParams(window.location.search).get('next')));
          }}
        />
      </Panel>
    </>
  );
}

type PasswordFormProps = { onSubmit: (values: Values) => Promise<void>; warnOnLeave?: boolean };

function PasswordForm({ onSubmit, warnOnLeave }: PasswordFormProps) {
  return (
    <AppForm
      schema={schema}
      defaultValues={EMPTY}
      warnOnLeave={warnOnLeave}
      className="flex max-w-80 flex-col items-stretch gap-5"
      onSubmit={async (values) => {
        try {
          await onSubmit(values);
        } catch (error) {
          throw withRetryTime(error);
        }
        return EMPTY;
      }}
    >
      <TextField name="currentPassword" label="현재 비밀번호" type="password" autoComplete="current-password" required />
      <TextField
        name="newPassword"
        label="새 비밀번호"
        type="password"
        autoComplete="new-password"
        required
        hint="영문, 숫자, 특수문자를 모두 포함해 8자 이상"
      />
      <TextField
        name="newPasswordConfirm"
        label="새 비밀번호 확인"
        type="password"
        autoComplete="new-password"
        required
      />
      <SaveBar>
        <SubmitButton>비밀번호 변경</SubmitButton>
      </SaveBar>
    </AppForm>
  );
}
