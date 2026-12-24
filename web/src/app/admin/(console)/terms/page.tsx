'use client';

import { formatAdminDate, TERMS_KINDS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import Link from 'next/link';
import { Suspense } from 'react';

import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { TERMS_API, termsLabel, toTermsType, type AdminTermsSummary } from '@/components/terms/adminTerms';
import { TermsStatusBadge } from '@/components/terms/TermsStatusBadge';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { toApiQuery, toListSearch, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

const SPEC: ListSpec = {
  filters: ['type'],
  sorts: [
    { value: 'versionNo,desc', label: '최근 버전순' },
    { value: 'versionNo,asc', label: '오래된 버전순' },
  ],
};

/** A-20 약관 버전 목록 (003 FR-002) */
export default function Page() {
  return (
    <Suspense>
      <TermsList />
    </Suspense>
  );
}

function TermsList() {
  const control = useListParams(SPEC);
  const { params } = control;
  const type = toTermsType(params.filters.type);
  const search = toApiQuery({ ...params, filters: { type } });
  const query = useQuery({
    queryKey: [TERMS_API, type, search],
    queryFn: () => apiFetch<PagedResult<AdminTermsSummary>>(`${TERMS_API}?${search}`),
    // 종류를 바꿨을 때 앞 종류의 버전이 새 탭 아래에 보이지 않게, 같은 종류일 때만 앞의 목록을 남겨 둠
    placeholderData: (previous, previousQuery) => (previousQuery?.queryKey[1] === type ? previous : undefined),
  });
  return (
    <>
      <PageHeader
        title="약관"
        crumb="CMS"
        actions={
          <ButtonLink variant="primary" href={`/admin/terms/new?type=${type}`}>
            <Plus aria-hidden className="size-5" />새 버전 등록
          </ButtonLink>
        }
      />
      <nav aria-label="약관 종류" className="mb-5 flex rounded-admin-card border border-divider bg-card">
        {TERMS_KINDS.map((kind) => (
          <Link
            key={kind.type}
            href={`?${toListSearch({ ...params, page: 1, filters: { type: kind.type } }, SPEC)}`}
            aria-current={kind.type === type ? 'page' : undefined}
            className="flex h-11 flex-1 items-center justify-center border-b-2 border-transparent text-text-muted aria-[current]:border-primary aria-[current]:font-bold aria-[current]:text-text"
          >
            {kind.label}
          </Link>
        ))}
      </nav>
      <PagedList
        caption={`${termsLabel(type)} 버전`}
        control={control}
        filters={[]}
        query={query}
        rowKey={({ id }) => id}
        columns={[
          {
            key: 'version',
            header: '버전',
            text: ({ versionNo }) => `v${versionNo}`,
            href: ({ id }) => `/admin/terms/${id}`,
          },
          { key: 'effectiveDate', header: '시행일', render: (row) => formatAdminDate(row.effectiveDate) },
          { key: 'status', header: '상태', render: ({ status }) => <TermsStatusBadge status={status} /> },
        ]}
        empty={<EmptyState message="등록한 버전이 없습니다." />}
      />
      <p className="mt-3 text-admin-caption text-text-muted">
        시행된 버전은 고칠 수 없습니다. 시행 예정 버전은 상세에서 고치거나 삭제할 수 있습니다.
      </p>
    </>
  );
}
