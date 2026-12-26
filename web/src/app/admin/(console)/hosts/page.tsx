'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { HostBadge } from '@/components/admin/hostParts';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { apiFetch } from '@/lib/api/client';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type HostSummary = components['schemas']['HostSummary'];

const API = '/api/admin/hosts';
const SPEC: ListSpec = {
  filters: ['status', 'activityName', 'memberName', 'approvedFrom', 'approvedTo'],
  sorts: [{ value: 'activityName,asc', label: '활동명 가나다순' }],
};

/** A-06 호스트 목록 (005 FR-003, 011 FR-004) */
export default function Page() {
  return (
    <>
      <PageHeader title="호스트" crumb="백오피스" />
      <Suspense>
        <HostList />
      </Suspense>
    </>
  );
}

function HostList() {
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [API, search],
    queryFn: () => apiFetch<PagedResult<HostSummary>>(`${API}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <PagedList
      caption="호스트"
      control={control}
      query={query}
      filters={[
        { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.host) },
        { name: 'activityName', label: '활동명', placeholder: '검색어' },
        { name: 'memberName', label: '회원 이름', placeholder: '검색어' },
        { name: 'approvedFrom', label: '승인일 시작', type: 'date' },
        { name: 'approvedTo', label: '승인일 끝', type: 'date' },
      ]}
      rowKey={({ memberId }) => memberId}
      columns={[
        {
          key: 'activityName',
          header: '활동명',
          text: ({ activityName }) => activityName,
          href: ({ memberId }) => `/admin/hosts/${memberId}`,
        },
        { key: 'memberName', header: '회원 이름', text: ({ memberName }) => memberName },
        // 011 FR-004: 서버가 가려서 주는 값 그대로
        { key: 'phone', header: '연락처', render: ({ maskedPhone }) => maskedPhone },
        { key: 'status', header: '상태', render: ({ status }) => <HostBadge status={status} /> },
        {
          key: 'programs',
          header: '공개 프로그램',
          align: 'right',
          render: ({ publicProgramCount }) => `${publicProgramCount.toLocaleString('ko-KR')}개`,
        },
        { key: 'approvedAt', header: '승인일', render: ({ approvedAt }) => formatAdminDateTime(approvedAt).split(' ')[0] },
      ]}
      empty={<EmptyState message="조건에 맞는 호스트가 없습니다." />}
    />
  );
}
