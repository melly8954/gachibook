'use client';

import { ApiClientError, formatAdminDate } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice, isConflict } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { RichText } from '@/components/richText/RichText';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

import { TERMS_API, termsLabel, termsListPath, type AdminTerms } from './adminTerms';
import { TermsStatusBadge } from './TermsStatusBadge';

export function TermsDetail({ id }: { id: string }) {
  const router = useRouter();
  const toast = useToast();
  const showActionError = useActionError();
  const [confirming, setConfirming] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);
  const api = `${TERMS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<AdminTerms>(api) });

  const remove = async ({ type, version }: AdminTerms) => {
    setDeleting(true);
    try {
      await apiFetch(`${api}?version=${version}`, { method: 'DELETE' });
      toast.success('약관 버전을 삭제했습니다.');
      // 뒤로 가기로 지운 버전에 돌아오지 않게 함
      router.replace(termsListPath(type));
    } catch (error) {
      setDeleting(false);
      setConfirming(false);
      if (isConflict(error)) {
        setConflict(error);
        return;
      }
      showActionError(error);
      if (error instanceof ApiClientError && error.code === 'TERMS_ALREADY_EFFECTIVE') {
        void query.refetch();
      }
    }
  };

  const reload = async () => {
    await query.refetch();
    setConflict(null);
  };

  return (
    // 전에 받아 둔 version으로 지우면 충돌하므로 새로 받은 뒤에 보임
    <QueryView query={query} fresh>
      {(terms) => {
        const name = `${termsLabel(terms.type)} v${terms.versionNo}`;
        return (
          <>
            <PageHeader
              title={name}
              crumb="CMS › 약관"
              actions={
                <>
                  <ButtonLink href={termsListPath(terms.type)}>목록</ButtonLink>
                  {terms.status === 'UPCOMING' && (
                    <>
                      <Button onClick={() => setConfirming(true)}>삭제</Button>
                      <ButtonLink variant="primary" href={`/admin/terms/${id}/edit`}>
                        수정
                      </ButtonLink>
                    </>
                  )}
                </>
              }
            />
            <div className="flex flex-col gap-5">
              {conflict && <ConflictNotice error={conflict} loading={query.isFetching} onReload={() => void reload()} />}
              <dl className="grid grid-cols-[120px_1fr] gap-y-3 rounded-admin-card border border-divider bg-card p-5">
                <Item label="종류">{termsLabel(terms.type)}</Item>
                <Item label="버전">v{terms.versionNo}</Item>
                <Item label="시행일">{formatAdminDate(terms.effectiveDate)}</Item>
                <Item label="상태">
                  <TermsStatusBadge status={terms.status} />
                </Item>
              </dl>
              <section className="rounded-admin-card border border-divider bg-card p-5">
                <h2 className="mb-4 text-admin-subtitle text-text-muted">본문</h2>
                <div className="max-w-[720px]">
                  <RichText markdown={terms.body} />
                </div>
              </section>
            </div>
            <ConfirmDialog
              open={confirming}
              title="약관 버전을 삭제하시겠습니까?"
              confirmLabel="삭제"
              pending={deleting}
              onConfirm={() => void remove(terms)}
              onClose={() => setConfirming(false)}
            >
              {name}(시행일 {formatAdminDate(terms.effectiveDate)})을 삭제합니다. 삭제한 버전은 되돌릴 수 없습니다.
            </ConfirmDialog>
          </>
        );
      }}
    </QueryView>
  );
}

function Item({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <>
      <dt className="text-text-muted">{label}</dt>
      <dd>{children}</dd>
    </>
  );
}
