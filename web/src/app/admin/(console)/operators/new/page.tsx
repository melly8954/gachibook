'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { z } from 'zod';

import { operatorSchema, RolesField } from '@/components/admin/OperatorFields';
import { Panel } from '@/components/admin/Panel';
import { TempPasswordDialog, type TempPassword } from '@/components/admin/TempPasswordDialog';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { PageHeader } from '@/components/layout/PageHeader';
import { apiFetch } from '@/lib/api/client';

const schema = operatorSchema.extend({ email: z.string().trim().min(1, '이메일을 입력하십시오.') });

/** A-24 운영자 계정 등록 (002 FR-002) */
export default function Page() {
  const router = useRouter();
  const [issued, setIssued] = useState<TempPassword | null>(null);
  return (
    <>
      <PageHeader title="운영자 계정 만들기" crumb="시스템 › 운영자 계정" />
      <Panel title="계정">
        <AppForm
          schema={schema}
          defaultValues={{ name: '', email: '', roles: [] }}
          className="flex max-w-[480px] flex-col gap-5"
          onSubmit={async (values) => {
            setIssued(await apiFetch<TempPassword>('/api/admin/operators', { method: 'POST', json: values }));
          }}
        >
          <TextField name="name" label="이름" required />
          <TextField name="email" label="이메일" type="email" required hint="만든 뒤에는 바꿀 수 없습니다." />
          <RolesField />
          <div>
            <SubmitButton>계정 만들기</SubmitButton>
          </div>
        </AppForm>
      </Panel>
      <TempPasswordDialog issued={issued} onClose={() => router.replace(`/admin/operators/${issued?.id}`)} />
    </>
  );
}
