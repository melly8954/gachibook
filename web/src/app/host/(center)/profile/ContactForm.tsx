'use client';

import { useState } from 'react';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { SubmitButton } from '@/components/form/SubmitButton';
import { BusinessFields, KindField, PhoneField } from '@/components/host/HostInfoFields';
import type { HostProfile } from '@/lib/host/profile';
import { checkBusiness, hostInfoShape, toHostInfoForm, toHostInfoValues } from '@/lib/host/schema';

import type { ProfileSaver } from './useProfileSave';

const { kind, phone, businessName, businessNumber } = hostInfoShape;
const schema = z.object({ kind, phone, businessName, businessNumber }).superRefine(checkBusiness);

const toValues = (profile: HostProfile): z.infer<typeof schema> => {
  const values = toHostInfoValues(profile);
  return {
    kind: values.kind,
    phone: values.phone,
    businessName: values.businessName,
    businessNumber: values.businessNumber,
  };
};

/** 연락처와 사업자 정보. 저장하면 바로 반영된다 (005 FR-005) */
export function ContactForm({ saver }: { saver: ProfileSaver }) {
  const toast = useToast();
  const [base, setBase] = useState(saver.profile);
  const adopt = (profile: HostProfile) => {
    setBase(profile);
    return toValues(profile);
  };
  return (
    <AppForm
      schema={schema}
      defaultValues={toValues(base)}
      onSubmit={async (values) => {
        // 소개는 따로 저장하므로 마지막으로 저장된 값을 보냄
        const change = toHostInfoForm({ ...values, intro: saver.current().intro });
        const saved = await saver.save(change, { profile: base, read: toValues });
        toast.success('연락처와 사업자 정보를 저장했어요.');
        return adopt(saved);
      }}
      onReload={async () => adopt(await saver.reload())}
    >
      <PhoneField />
      <KindField />
      <BusinessFields />
      <div className="flex justify-end">
        <SubmitButton>연락처와 사업자 정보 저장</SubmitButton>
      </div>
    </AppForm>
  );
}
