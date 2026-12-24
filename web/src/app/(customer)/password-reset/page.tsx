'use client';

import type { components } from '@gachibook/api-types';
import { useState } from 'react';
import { z } from 'zod';

import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { AccountPanel } from '@/components/member/AccountPanel';
import { BottomAction } from '@/components/member/BottomAction';
import { Notice } from '@/components/member/Notice';
import { SubmitButton } from '@/components/form/SubmitButton';
import { apiFetch } from '@/lib/api/client';
import { retryAfterSeconds } from '@/lib/form/asFieldError';
import { remainingTime } from '@/lib/member/errors';
import { email } from '@/lib/member/schema';
import { useMailLimit } from '@/lib/member/useMailLimit';

type Requested = components['schemas']['PasswordResetRequested'];

const schema = z.object({ email });

/** C-09 비밀번호 재설정 요청 (004 FR-002). 가입한 이메일인지는 밝히지 않는다 */
export default function Page() {
  const mail = useMailLimit();
  const [sent, setSent] = useState(false);
  return (
    <AccountPanel title="비밀번호 재설정">
      <p className="text-text-muted">가입한 이메일로 비밀번호를 다시 정하는 링크를 보내 드려요.</p>
      <AppForm
        schema={schema}
        defaultValues={{ email: '' }}
        warnOnLeave={false}
        onSubmit={async (values) => {
          try {
            const { resendAfterSeconds } = await apiFetch<Requested>('/api/auth/password-resets', {
              method: 'POST',
              json: values,
            });
            mail.wait(resendAfterSeconds);
            setSent(true);
          } catch (error) {
            const seconds = retryAfterSeconds(error);
            if (seconds === null) {
              throw error;
            }
            mail.wait(seconds, true);
            return NOT_SAVED;
          }
        }}
      >
        <TextField
          name="email"
          label="이메일"
          type="email"
          autoComplete="username"
          error={mail.message}
          onChange={() => {
            mail.reset();
            setSent(false);
          }}
        />
        {sent && (
          <Notice>
            가입한 이메일이면 링크가 담긴 메일이 가요. 메일이 오지 않으면 스팸함도 확인해 주세요.
          </Notice>
        )}
        <BottomAction>
          <SubmitButton disabled={mail.seconds > 0}>
            {mail.seconds > 0
              ? `다시 받기 (${remainingTime(mail.seconds)})`
              : sent
                ? '재설정 링크 다시 받기'
                : '재설정 링크 받기'}
          </SubmitButton>
        </BottomAction>
      </AppForm>
    </AccountPanel>
  );
}
