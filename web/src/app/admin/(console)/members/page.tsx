'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { AccessNotice } from '@/components/admin/AccessNotice';
import { ExportButtons } from '@/components/admin/ExportButtons';
import { MemberBadge } from '@/components/admin/MemberBadge';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { ADMIN_MEMBERS_API, adminMemberPath } from '@/lib/admin/operations';
import { apiFetch } from '@/lib/api/client';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type Member = components['schemas']['AdminMemberItem'];

const SPEC: ListSpec = {
  filters: ['name', 'email', 'joinedFrom', 'joinedTo', 'host', 'status'],
  sorts: [{ value: 'name,asc', label: '이름 가나다순' }],
};

/** A-08 회원 목록 (011 FR-003, FR-004, FR-005) */
export default function Page() {
  return (
    <Suspense>
      <Members />
    </Suspense>
  );
}

function Members() {
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [ADMIN_MEMBERS_API, search],
    queryFn: () => apiFetch<PagedResult<Member>>(`${ADMIN_MEMBERS_API}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <>
      <PageHeader
        title="회원"
        crumb="백오피스"
        actions={
          <ExportButtons
            api={ADMIN_MEMBERS_API}
            conditions={control.params.filters}
            count={query.data?.totalElements}
          />
        }
      />
      <AccessNotice kind="list" />
      <PagedList
        caption="회원"
        control={control}
        query={query}
        filters={[
          { name: 'name', label: '이름', placeholder: '검색어' },
          { name: 'email', label: '이메일', placeholder: '검색어' },
          { name: 'joinedFrom', label: '가입일 시작', type: 'date' },
          { name: 'joinedTo', label: '가입일 끝', type: 'date' },
          { name: 'host', label: '호스트 여부', options: toOptions({ true: '호스트', false: '호스트 아님' }) },
          { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.member) },
        ]}
        rowKey={({ memberId }) => memberId}
        columns={[
          { key: 'name', header: '이름', text: ({ name }) => name, href: ({ memberId }) => adminMemberPath(memberId) },
          // 011 FR-004: 서버가 가려서 주는 값 그대로
          { key: 'email', header: '이메일', text: ({ maskedEmail }) => maskedEmail },
          { key: 'phone', header: '연락처', render: ({ maskedPhone }) => maskedPhone },
          { key: 'joinedAt', header: '가입일', render: ({ joinedAt }) => formatAdminDateTime(joinedAt).split(' ')[0] },
          { key: 'host', header: '호스트', render: ({ host }) => (host ? '호스트' : '-') },
          {
            key: 'status',
            header: '상태',
            render: ({ status, deletionScheduledAt }) => (
              <span className="flex items-center gap-2">
                <MemberBadge status={status} />
                {deletionScheduledAt && (
                  <span className="text-admin-caption text-text-muted">
                    {`${formatAdminDateTime(deletionScheduledAt).split(' ')[0]} 삭제 예정`}
                  </span>
                )}
              </span>
            ),
          },
        ]}
        empty={<EmptyState message="조건에 맞는 회원이 없습니다." />}
      />
    </>
  );
}
