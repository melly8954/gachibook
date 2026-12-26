'use client';

import { ApiClientError, asFieldError, FORM_TOP, formatDateTime } from '@gachibook/shared';
import { withRetryTime } from '@gachibook/shared/member';
import { useState } from 'react';
import { z } from 'zod';

import { Dialog } from '@/components/feedback/Dialog';
import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { CheckboxField, TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { useEnter, type Destination } from '@/lib/member/useEnter';

const schema = z.object({
  email: z.string().trim().min(1, '이메일을 입력해 주세요.'),
  password: z.string().min(1, '비밀번호를 입력해 주세요.'),
  remember: z.boolean(),
});
type Values = z.infer<typeof schema>;

/** 탈퇴 유예 중인 계정. 철회할 때 다시 보낼 입력을 창이 열린 동안만 들고 있는다 */
type Pending = { values: Values; deletionScheduledAt: string };

/** 회원 로그인 양식과 탈퇴 철회 창. 손님 웹(C-07)과 호스트 센터(H-01)가 함께 쓴다 (004 FR-001, FR-004) */
export function LoginForm({ destination }: { destination?: Destination }) {
  const enter = useEnter(destination);
  const [pending, setPending] = useState<Pending | null>(null);
  return (
    <>
      <AppForm
        schema={schema}
        defaultValues={{ email: '', password: '', remember: false }}
        warnOnLeave={false}
        onSubmit={async (values) => {
          try {
            await apiFetch('/api/auth/login', { method: 'POST', json: values });
          } catch (error) {
            if (error instanceof ApiClientError && error.code === 'MEMBER_WITHDRAWAL_PENDING') {
              const { deletionScheduledAt } = error.details as { deletionScheduledAt: string };
              setPending({ values, deletionScheduledAt });
              return NOT_SAVED;
            }
            throw asFieldError(withRetryTime(error), 'LOGIN_FAILED', FORM_TOP);
          }
          await enter();
        }}
      >
        <TextField name="email" label="이메일" type="email" autoComplete="username" />
        <TextField name="password" label="비밀번호" type="password" autoComplete="current-password" />
        <CheckboxField name="remember" label="로그인 유지" />
        <SubmitButton>로그인</SubmitButton>
      </AppForm>
      <WithdrawalCancelDialog pending={pending} enter={enter} onClose={() => setPending(null)} />
    </>
  );
}

type WithdrawalCancelDialogProps = { pending: Pending | null; enter: () => Promise<void>; onClose: () => void };

/** 탈퇴를 철회할지 묻는 창. 닫으면 로그인하지 않고 남는다 */
function WithdrawalCancelDialog({ pending, enter, onClose }: WithdrawalCancelDialogProps) {
  const showActionError = useActionError();
  const [sending, setSending] = useState(false);

  const cancelWithdrawal = async () => {
    setSending(true);
    try {
      await apiFetch('/api/auth/withdrawal-cancellation', { method: 'POST', json: pending?.values });
      await enter();
    } catch (error) {
      // 짧은 안내는 열린 창 뒤에 가려지므로 창을 닫고 알림
      onClose();
      showActionError(error);
    } finally {
      setSending(false);
    }
  };

  return (
    <Dialog open={pending !== null} title="탈퇴를 철회할까요?" onEscape={sending ? undefined : onClose}>
      <p className="mt-2 text-text-muted">
        탈퇴 처리 중인 계정이에요.{' '}
        {pending && `${formatDateTime(pending.deletionScheduledAt)}에 개인정보가 삭제될 예정이에요. `}
        탈퇴를 철회하면 바로 로그인돼요.
      </p>
      <div className="mt-5 flex flex-col-reverse gap-2 md:flex-row md:justify-end">
        <Button onClick={onClose} disabled={sending}>
          닫기
        </Button>
        <Button variant="primary" onClick={() => void cancelWithdrawal()} loading={sending}>
          탈퇴 철회
        </Button>
      </div>
    </Dialog>
  );
}
