import type { components } from '@gachibook/api-types';
import { retryAfterSeconds } from '@gachibook/shared';
import { email, remainingTime } from '@gachibook/shared/member';
import { useState } from 'react';
import { z } from 'zod';

import { AppForm, NOT_SAVED, SubmitButton } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { Centered } from '@/components/layout/Centered';
import { Screen } from '@/components/layout/Screen';
import { FormHeading } from '@/components/member/FormHeading';
import { Notice } from '@/components/member/Notice';
import { apiFetch } from '@/lib/api/client';
import { useMailLimit } from '@/lib/member/useMailLimit';

type Requested = components['schemas']['PasswordResetRequested'];

const schema = z.object({ email });

/** C-09 비밀번호 재설정 요청 (004 FR-002). 가입한 이메일인지는 밝히지 않는다 */
export default function PasswordResetScreen() {
  const mail = useMailLimit();
  const [sent, setSent] = useState(false);
  return (
    <Screen title="비밀번호 재설정">
      <Centered>
        <FormHeading center title="가입한 이메일을 알려 주세요" description="비밀번호를 다시 정하는 링크를 보내 드려요." />
        <AppForm
          embedded
          schema={schema}
          defaultValues={{ email: '' }}
          warnOnLeave={false}
          footer={
            <SubmitButton disabled={mail.seconds > 0}>
              {mail.seconds > 0
                ? `다시 받기 (${remainingTime(mail.seconds)})`
                : sent
                  ? '재설정 링크 다시 받기'
                  : '재설정 링크 받기'}
            </SubmitButton>
          }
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
            keyboardType="email-address"
            autoCapitalize="none"
            autoCorrect={false}
            autoComplete="email"
            error={mail.message}
            onChangeText={() => {
              mail.reset();
              setSent(false);
            }}
          />
          {sent && (
            <Notice>가입한 이메일이면 링크가 담긴 메일이 가요. 메일이 오지 않으면 스팸함도 확인해 주세요.</Notice>
          )}
        </AppForm>
      </Centered>
    </Screen>
  );
}
