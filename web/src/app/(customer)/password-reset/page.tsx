'use client';

import type { components } from '@gachibook/api-types';
import { retryAfterSeconds } from '@gachibook/shared';
import { email, remainingTime } from '@gachibook/shared/member';
import { useState } from 'react';
import { z } from 'zod';

import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { AccountPanel } from '@/components/member/AccountPanel';
import { FormHeading } from '@/components/member/FormHeading';
import { Notice } from '@/components/member/Notice';
import { SubmitButton } from '@/components/form/SubmitButton';
import { apiFetch } from '@/lib/api/client';
import { useMailLimit } from '@/lib/member/useMailLimit';

type Requested = components['schemas']['PasswordResetRequested'];

const schema = z.object({ email });

/** C-09 비밀번호 재설정 요청 (004 FR-002). 가입한 이메일인지는 밝히지 않는다 */
export default function Page() {
  const mail = useMailLimit();
  const [sent, setSent] = useState(false);
  return (
    <AccountPanel centered title="비밀번호 재설정">
      <FormHeading
        title="가입한 이메일을 알려 주세요"
        description="비밀번호를 다시 정하는 링크를 보내 드려요."
        className="max-md:text-center"
      />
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
        <SubmitButton disabled={mail.seconds > 0}>
          {mail.seconds > 0
            ? `다시 받기 (${remainingTime(mail.seconds)})`
            : sent
              ? '재설정 링크 다시 받기'
              : '재설정 링크 받기'}
        </SubmitButton>
      </AppForm>
    </AccountPanel>
  );
}
