'use client';

import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useEffect } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { apiFetch } from '@/lib/api/client';

import { TERMS_API, termsLabel, termsListPath, type AdminTerms } from './adminTerms';
import { TermsForm, type TermsValues } from './TermsForm';

const toValues = ({ type, effectiveDate, body }: AdminTerms): TermsValues => ({ type, effectiveDate, body });

export function TermsEdit({ id }: { id: string }) {
  const router = useRouter();
  const toast = useToast();
  const queryClient = useQueryClient();
  const api = `${TERMS_API}/${id}`;
  const detailPath = `/admin/terms/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<AdminTerms>(api) });

  const save = async ({ effectiveDate, body }: TermsValues, version: number) => {
    const saved = await apiFetch<AdminTerms>(api, { method: 'PUT', json: { body, effectiveDate, version } });
    queryClient.setQueryData([api], saved);
    toast.success('약관을 저장했습니다.');
    router.replace(detailPath);
  };

  return (
    <QueryView query={query} fresh>
      {(terms) =>
        terms.status === 'UPCOMING' ? (
          <>
            <PageHeader
              title={`${termsLabel(terms.type)} v${terms.versionNo} 수정`}
              crumb="CMS"
              back={[
                { href: termsListPath(terms.type), label: '약관' },
                { href: detailPath, label: `${termsLabel(terms.type)} v${terms.versionNo}` },
              ]}
            />
            <TermsForm
              typeFixed
              defaultValues={toValues(terms)}
              onSubmit={(values) => save(values, terms.version)}
              onReload={async () => toValues((await query.refetch({ throwOnError: true })).data as AdminTerms)}
              submitLabel="저장"
              cancelHref={detailPath}
            />
          </>
        ) : (
          <Redirect to={detailPath} />
        )
      }
    </QueryView>
  );
}

// 003 FR-002: 시행된 버전은 고칠 수 없어 상세로 보냄
function Redirect({ to }: { to: string }) {
  const router = useRouter();
  useEffect(() => router.replace(to), [router, to]);
  return null;
}
