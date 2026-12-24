'use client';

import { useQuery } from '@tanstack/react-query';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { TextAreaField, TextField } from '@/components/form/fields';
import { SubmitButton } from '@/components/form/SubmitButton';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { apiFetch } from '@/lib/api/client';

const API = '/api/admin/e2e/form';
const schema = z.object({
  title: z.string().min(1, '제목을 입력하십시오.'),
  memo: z.string().min(1, '메모를 입력하십시오.'),
});
type Values = z.infer<typeof schema>;
type Detail = Values & { version: number };

const toValues = ({ title, memo }: Detail): Values => ({ title, memo });

export default function Page() {
  const toast = useToast();
  const query = useQuery({ queryKey: [API], queryFn: () => apiFetch<Detail>(API) });
  return (
    <>
      <PageHeader title="양식" />
      <QueryView query={query} fresh>
        {(detail) => (
          <AppForm
            schema={schema}
            defaultValues={toValues(detail)}
            onSubmit={async (values) => {
              const saved = await apiFetch<Detail>(API, {
                method: 'PUT',
                json: { ...values, version: detail.version },
              });
              toast.success('저장했습니다.');
              return toValues(saved);
            }}
            onReload={async () => toValues((await query.refetch({ throwOnError: true })).data as Detail)}
          >
            <TextField name="title" label="제목" required />
            <TextAreaField name="memo" label="메모" required hint="목록에는 보이지 않습니다." />
            <div className="flex justify-end">
              <SubmitButton>저장</SubmitButton>
            </div>
          </AppForm>
        )}
      </QueryView>
    </>
  );
}
