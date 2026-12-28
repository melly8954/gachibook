'use client';

import { errorKind } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { z } from 'zod';

import { operatorSchema, RolesField } from '@/components/admin/OperatorFields';
import { Panel } from '@/components/admin/Panel';
import { TempPasswordDialog, type TempPassword } from '@/components/admin/TempPasswordDialog';
import { Forbidden } from '@/components/error/Forbidden';
import { AppForm } from '@/components/form/AppForm';
import { TextField } from '@/components/form/fields';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { PageHeader } from '@/components/layout/PageHeader';
import { apiFetch } from '@/lib/api/client';

const API = '/api/admin/operators';
const schema = operatorSchema.extend({ email: z.string().trim().min(1, '이메일을 입력하십시오.') });

/** A-24 운영자 계정 등록 (002 FR-002) */
export default function Page() {
  const router = useRouter();
  const [issued, setIssued] = useState<TempPassword | null>(null);
  // 양식은 서버 데이터 없이도 그려지므로, 같은 권한이 필요한 목록 API로 확인 (002 FR-003)
  const { error } = useQuery({ queryKey: [API, 'access'], queryFn: () => apiFetch(`${API}?page=1&size=10`) });
  if (error && errorKind(error) === 'forbidden') {
    return <Forbidden />;
  }
  return (
    <>
      <PageHeader title="운영자 계정 만들기" crumb="시스템" back={{ href: '/admin/operators', label: '운영자 계정' }} />
      <Panel title="계정">
        <AppForm
          schema={schema}
          defaultValues={{ name: '', email: '', roles: [] }}
          className="flex max-w-[480px] flex-col gap-5"
          onSubmit={async (values) => {
            setIssued(await apiFetch<TempPassword>(API, { method: 'POST', json: values }));
          }}
        >
          <TextField name="name" label="이름" required />
          <TextField name="email" label="이메일" type="email" required hint="만든 뒤에는 바꿀 수 없습니다." />
          <RolesField />
          <SaveBar>
            <SubmitButton>계정 만들기</SubmitButton>
          </SaveBar>
        </AppForm>
      </Panel>
      <TempPasswordDialog issued={issued} onClose={() => router.replace(`/admin/operators/${issued?.id}`)} />
    </>
  );
}
