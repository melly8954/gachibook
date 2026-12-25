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
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { useWatch } from 'react-hook-form';
import { Pressable, View } from 'react-native';
import { z } from 'zod';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { AppForm, NOT_SAVED, SubmitButton } from '@/components/form/AppForm';
import { CheckboxField, TextField } from '@/components/form/fields';
import { Screen } from '@/components/layout/Screen';
import { Skeleton } from '@/components/list/Skeleton';
import { EmailVerification, NOT_VERIFIED, type EmailStatus } from '@/components/member/EmailVerification';
import { FormHeading } from '@/components/member/FormHeading';
import { GuestOnly } from '@/components/member/GuestOnly';
import { Notice } from '@/components/member/Notice';
import { AppText } from '@/components/ui/AppText';
import { apiFetch } from '@/lib/api/client';
import { saveLogin } from '@/lib/member/session';
import { useEnter } from '@/lib/member/useEnter';

type Terms = components['schemas']['PublicTerms'];
type LoginResponse = components['schemas']['LoginResponse'];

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

/** C-08 회원가입 (004 FR-001, 003 FR-002) */
export default function SignupScreen() {
  return (
    <Screen title="회원가입" scroll={false}>
      <GuestOnly>
        <Signup />
      </GuestOnly>
    </Screen>
  );
}

/** 가입 양식. 거절된 뒤에도 입력을 남기고, 다시 받아야 하는 것만 푼다 (004 screens 2장) */
function Signup() {
  const enter = useEnter();
  const [emailStatus, setEmailStatus] = useState<EmailStatus>(NOT_VERIFIED);
  const [termsChanged, setTermsChanged] = useState(false);
  // 동의한 뒤에 버전이 몰래 바뀌면 보지 않은 약관에 동의하게 된다. 그래서 직접 부를 때만 다시 받으며,
  // 약관 전문을 보고 돌아올 때 다시 받는 QueryView도 쓰지 않는다
  const terms = useQuery({
    queryKey: ['signup-terms'],
    queryFn: async () => {
      const [service, privacy] = await Promise.all([readTerms('TERMS_OF_SERVICE'), readTerms('PRIVACY_CONSENT')]);
      return { serviceId: service.current.id, privacyId: privacy.current.id };
    },
    staleTime: Infinity,
    gcTime: 0,
  });

  if (terms.data === undefined) {
    return (
      <View className="flex-1 p-4">
        {terms.error && !terms.isFetching ? (
          <ErrorScreen error={terms.error} onRetry={() => void terms.refetch()} />
        ) : (
          <Skeleton />
        )}
      </View>
    );
  }
  const { serviceId, privacyId } = terms.data;
  return (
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
          await saveLogin(
            await apiFetch<LoginResponse>('/api/auth/signup', {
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
            }),
          );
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
      }}
      onSaved={enter}
      leaveOnSaved
      footer={<SignupButton />}
    >
      <View className="pt-2">
        <FormHeading title="이메일부터 인증할게요" description="가입에 쓸 이메일로 인증 코드를 보내 드려요." />
      </View>
      <EmailVerification status={emailStatus} onChange={setEmailStatus} />
      <TextField
        name="password"
        label="비밀번호"
        secureTextEntry
        autoCapitalize="none"
        autoComplete="new-password"
        required
        hint={PASSWORD_HINT}
      />
      <TextField
        name="passwordConfirm"
        label="비밀번호 확인"
        secureTextEntry
        autoCapitalize="none"
        autoComplete="new-password"
        required
      />
      <TextField name="name" label="이름" autoComplete="name" required />
      <TextField
        name="phone"
        label="연락처"
        keyboardType="phone-pad"
        autoComplete="tel"
        placeholder={PHONE_PLACEHOLDER}
        required
      />
      <Consents changed={termsChanged} />
    </AppForm>
  );
}

function Consents({ changed }: { changed: boolean }) {
  return (
    <View>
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
    </View>
  );
}

/** 입력하던 양식을 남겨 두고 위에 여는 약관 (C-15) */
function TermsLink({ type, children }: { type: TermsType; children: string }) {
  const router = useRouter();
  const kind = TERMS_KINDS.find((item) => item.type === type);
  return (
    <Pressable
      accessibilityRole="link"
      accessibilityLabel={`${kind?.label} 보기`}
      onPress={() => kind && router.push({ pathname: '/terms/[type]', params: { type: kind.slug } })}
      className="min-h-12 min-w-12 justify-center self-start"
    >
      <AppText variant="caption" bold tone="primary">
        {children}
      </AppText>
    </Pressable>
  );
}

function SignupButton() {
  const agreed = useWatch({ name: ['ageConfirmed', 'serviceAgreed', 'privacyAgreed'] }).every(Boolean);
  return (
    <>
      {!agreed && (
        <AppText variant="caption" tone="muted">
          필수 항목에 모두 동의해야 가입할 수 있어요.
        </AppText>
      )}
      <SubmitButton disabled={!agreed}>가입하기</SubmitButton>
    </>
  );
}
