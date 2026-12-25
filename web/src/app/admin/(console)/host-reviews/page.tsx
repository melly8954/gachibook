'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { HostReviewBadge } from '@/components/admin/hostParts';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { apiFetch } from '@/lib/api/client';
import { REVIEW_TYPE_LABELS } from '@/lib/host/labels';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';
import { toOptions } from '@/lib/list/toOptions';

type HostReviewSummary = components['schemas']['HostReviewSummary'];

const API = '/api/admin/host-reviews';
const SPEC: ListSpec = {
  filters: ['type', 'status', 'requestedFrom', 'requestedTo', 'activityName'],
  sorts: [{ value: 'requestedAt,asc', label: '오래된 순' }],
  defaults: { status: 'PENDING' },
};

/** A-04 입점 신청 목록 (005 FR-002, FR-006) */
export default function Page() {
  return (
    <>
      <PageHeader title="입점 신청" crumb="백오피스" />
      <Suspense>
        <HostReviewList />
      </Suspense>
    </>
  );
}

function HostReviewList() {
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [API, search],
    queryFn: () => apiFetch<PagedResult<HostReviewSummary>>(`${API}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <PagedList
      caption="입점 신청"
      control={control}
      query={query}
      filters={[
        { name: 'type', label: '종류', options: toOptions(REVIEW_TYPE_LABELS) },
        { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.hostReview) },
        { name: 'requestedFrom', label: '요청일 시작', type: 'date' },
        { name: 'requestedTo', label: '요청일 끝', type: 'date' },
        { name: 'activityName', label: '활동명', placeholder: '검색어' },
      ]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'type', header: '종류', render: ({ type }) => REVIEW_TYPE_LABELS[type] },
        { key: 'activityName', header: '활동명', text: requestedName, href: ({ id }) => `/admin/host-reviews/${id}` },
        { key: 'memberName', header: '회원 이름', text: ({ memberName }) => memberName },
        { key: 'requestedAt', header: '요청 시각', render: ({ requestedAt }) => formatAdminDateTime(requestedAt) },
        { key: 'status', header: '상태', render: ({ status }) => <HostReviewBadge status={status} /> },
      ]}
      empty={<EmptyState message="조건에 맞는 요청이 없습니다." />}
    />
  );
}

const requestedName = ({ type, activityName, previousActivityName }: HostReviewSummary) =>
  type === 'NAME_CHANGE' ? `${previousActivityName} → ${activityName}` : activityName;
