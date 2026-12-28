'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { StatusBadge } from '@/components/display/StatusBadge';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { apiFetch } from '@/lib/api/client';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

type Row = { id: number; title: string; name?: string; memo?: string; reason?: string };

const SPEC: ListSpec = {
  filters: ['keyword', 'status'],
  sorts: [
    { value: 'createdAt,desc', label: '최근순' },
    { value: 'title,asc', label: '제목순' },
  ],
};

export default function Page() {
  return (
    <Suspense>
      <ItemList />
    </Suspense>
  );
}

function ItemList() {
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: ['e2e-items', search],
    queryFn: () => apiFetch<PagedResult<Row>>(`/api/admin/e2e/items?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <>
      <PageHeader title="목록" crumb="백오피스" />
      <PagedList
        caption="시험 목록"
        control={control}
        query={query}
        filters={[
          { name: 'keyword', label: '검색어', placeholder: '제목' },
          { name: 'status', label: '상태', options: [{ value: 'CONFIRMED', label: '예약 확정' }] },
        ]}
        rowKey={(row) => row.id}
        columns={[
          { key: 'id', header: '번호', render: (row) => row.id, align: 'right' },
          { key: 'title', header: '제목', text: (row) => row.title, href: () => '/admin/e2e/data' },
          { key: 'name', header: '이름', text: (row) => row.name ?? '-' },
          { key: 'memo', header: '메모', text: (row) => row.memo ?? '-' },
          { key: 'reason', header: '사유', text: (row) => row.reason ?? '-' },
          { key: 'at', header: '신청 시각', render: () => '2026-12-24 14:00' },
          { key: 'status', header: '상태', render: () => <StatusBadge tone="green" label="예약 확정" /> },
        ]}
        empty={<EmptyState message="조건에 맞는 항목이 없습니다." />}
      />
    </>
  );
}
