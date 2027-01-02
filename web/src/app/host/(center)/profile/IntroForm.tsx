'use client';

import { useState } from 'react';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { SubmitButton } from '@/components/form/SubmitButton';
import { IntroField } from '@/components/host/HostInfoFields';
import type { HostProfile } from '@/lib/host/profile';
import { hostInfoShape } from '@/lib/host/schema';

import type { ProfileSaver } from './useProfileSave';

const schema = z.object({ intro: hostInfoShape.intro });

const toValues = ({ intro }: HostProfile) => ({ intro });

/** 호스트 소개. 저장하면 바로 반영된다 (005 FR-005) */
export function IntroForm({ saver }: { saver: ProfileSaver }) {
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
      className="flex flex-col gap-2"
      onSubmit={async (values) => {
        const saved = await saver.save(values, { profile: base, read: toValues });
        toast.success('소개를 저장했어요.');
        return adopt(saved);
      }}
      onReload={async () => adopt(await saver.reload())}
    >
      <IntroField />
      <div className="flex justify-end">
        <SubmitButton>소개 저장</SubmitButton>
      </div>
    </AppForm>
  );
}
