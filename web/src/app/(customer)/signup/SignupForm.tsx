'use client';

import type { components } from '@gachibook/api-types';
import { ApiClientError, TERMS_KINDS, type TermsType } from '@gachibook/shared';
import {
  email,
  name,
  newPassword,
  PASSWORD_HINT,
  PASSWORD_MISMATCH,
  passwordConfirm,
  phone,
  PHONE_PLACEHOLDER,
} from '@gachibook/shared/member';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useWatch } from 'react-hook-form';
import { z } from 'zod';

import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { CheckboxField, TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { QueryView } from '@/components/list/QueryView';
import { BottomAction } from '@/components/member/BottomAction';
import { FormHeading } from '@/components/member/FormHeading';
import { Notice } from '@/components/member/Notice';
import { apiFetch } from '@/lib/api/client';
import { useEnter } from '@/lib/member/useEnter';

import { EmailVerification, NOT_VERIFIED, type EmailStatus } from './EmailVerification';

type Terms = components['schemas']['PublicTerms'];

const schema = z
  .object({
    email,
    // 코드는 다 넣는 순간 서버가 확인하므로 양식은 검사하지 않음
    code: z.string(),
    password: newPassword,
    passwordConfirm,
    name,
    phone,
    ageConfirmed: z.boolean(),
    serviceAgreed: z.boolean(),
    privacyAgreed: z.boolean(),
  })
  .refine((values) => values.password === values.passwordConfirm, {
    path: ['passwordConfirm'],
    message: PASSWORD_MISMATCH,
  });

const EMPTY: z.infer<typeof schema> = {
  email: '',
  code: '',
  password: '',
  passwordConfirm: '',
  name: '',
  phone: '',
  ageConfirmed: false,
  serviceAgreed: false,
  privacyAgreed: false,
};

const readTerms = (type: TermsType) => apiFetch<Terms>(`/api/terms/${type}`);

/** 가입 양식. 거절된 뒤에도 입력을 남기고, 다시 받아야 하는 것만 푼다 (004 screens 2장) */
export function SignupForm() {
  const enter = useEnter();
  const [emailStatus, setEmailStatus] = useState<EmailStatus>(NOT_VERIFIED);
  const [termsChanged, setTermsChanged] = useState(false);
  const terms = useQuery({
    queryKey: ['signup-terms'],
    queryFn: async () => {
      const [service, privacy] = await Promise.all([readTerms('TERMS_OF_SERVICE'), readTerms('PRIVACY_CONSENT')]);
      return { serviceId: service.current.id, privacyId: privacy.current.id };
    },
    // 동의한 뒤에 버전이 몰래 바뀌면 보지 않은 약관에 동의하게 되므로, 직접 부를 때만 다시 받음
    staleTime: Infinity,
    gcTime: 0,
  });

  return (
    <QueryView query={terms}>
      {({ serviceId, privacyId }) => (
        <AppForm
          schema={schema}
          defaultValues={EMPTY}
          onSubmit={async (values, form) => {
            const rejectEmail = (message: string, canLogin = false): typeof NOT_SAVED => {
              form.setValue('code', '');
              setEmailStatus({ ...NOT_VERIFIED, error: message, canLogin });
              form.setFocus('email');
              return NOT_SAVED;
            };
            if (emailStatus.token === null) {
              return rejectEmail('이메일 인증을 마쳐 주세요.');
            }
            try {
              await apiFetch('/api/auth/signup', {
                method: 'POST',
                json: {
                  email: values.email,
                  verificationToken: emailStatus.token,
                  password: values.password,
                  name: values.name,
                  phone: values.phone,
                  ageConfirmed: values.ageConfirmed,
                  termsOfServiceId: serviceId,
                  privacyConsentId: privacyId,
                },
              });
            } catch (error) {
              switch (error instanceof ApiClientError ? error.code : null) {
                case 'TERMS_OUTDATED':
                  await terms.refetch({ throwOnError: true });
                  form.setValue('serviceAgreed', false);
                  form.setValue('privacyAgreed', false);
                  setTermsChanged(true);
                  return NOT_SAVED;
                case 'SIGNUP_VERIFICATION_EXPIRED':
                  return rejectEmail((error as ApiClientError).message);
                case 'SIGNUP_EMAIL_TAKEN':
                case 'SIGNUP_WITHDRAWAL_PENDING':
                  return rejectEmail((error as ApiClientError).message, true);
                default:
                  throw error;
              }
            }
            await enter();
          }}
        >
          <FormHeading
            title="이메일부터 인증할게요"
            description="가입에 쓸 이메일로 인증 코드를 보내 드려요."
            className="pt-2 md:hidden"
          />
          <EmailVerification status={emailStatus} onChange={setEmailStatus} />
          <TextField
            name="password"
            label="비밀번호"
            type="password"
            autoComplete="new-password"
            required
            hint={PASSWORD_HINT}
          />
          <TextField name="passwordConfirm" label="비밀번호 확인" type="password" autoComplete="new-password" required />
          <TextField name="name" label="이름" autoComplete="name" required />
          <TextField
            name="phone"
            label="연락처"
            type="tel"
            format="phone"
            autoComplete="tel"
            placeholder={PHONE_PLACEHOLDER}
            required
          />
          <Consents changed={termsChanged} />
          <SignupButton />
        </AppForm>
      )}
    </QueryView>
  );
}

function Consents({ changed }: { changed: boolean }) {
  return (
    <div>
      {changed && <Notice>약관이 바뀌었어요. 새 약관을 확인하고 다시 동의해 주세요.</Notice>}
      <CheckboxField name="ageConfirmed" label="만 14세 이상이에요" required />
      <CheckboxField
        name="serviceAgreed"
        label="이용약관 동의"
        required
        action={<TermsLink type="TERMS_OF_SERVICE">보기</TermsLink>}
      />
      <CheckboxField
        name="privacyAgreed"
        label="개인정보 수집·이용 동의"
        required
        action={<TermsLink type="PRIVACY_CONSENT">보기</TermsLink>}
      />
      <TermsLink type="PRIVACY_POLICY">개인정보처리방침</TermsLink>
    </div>
  );
}

/** 입력하던 양식을 지키려고 새 탭으로 여는 약관 (C-15) */
function TermsLink({ type, children }: { type: TermsType; children: string }) {
  const kind = TERMS_KINDS.find((item) => item.type === type);
  return (
    <a
      href={`/terms/${kind?.slug}`}
      target="_blank"
      rel="noopener"
      aria-label={`${kind?.label} 보기 (새 탭)`}
      className="inline-flex min-h-12 items-center text-caption font-bold! text-primary"
    >
      {children}
    </a>
  );
}

function SignupButton() {
  const agreed = useWatch({ name: ['ageConfirmed', 'serviceAgreed', 'privacyAgreed'] }).every(Boolean);
  return (
    <BottomAction>
      {!agreed && <p className="text-caption text-text-muted">필수 항목에 모두 동의해야 가입할 수 있어요.</p>}
      <SubmitButton disabled={!agreed}>가입하기</SubmitButton>
    </BottomAction>
  );
}
