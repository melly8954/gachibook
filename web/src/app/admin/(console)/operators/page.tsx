'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { ActiveBadge, OtpBadge } from '@/components/admin/OperatorBadges';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { ButtonLink } from '@/components/ui/Button';
import { OPERATOR_ROLES, roleNames } from '@/lib/admin/roles';
import { apiFetch } from '@/lib/api/client';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

type OperatorSummary = components['schemas']['OperatorSummary'];

const API = '/api/admin/operators';
const SPEC: ListSpec = {
  filters: ['keyword', 'role', 'active'],
  sorts: [{ value: 'name,asc', label: '이름순' }],
};

/** A-23 운영자 계정 목록 (002 FR-002) */
export default function Page() {
  return (
    <>
      <PageHeader
        title="운영자 계정"
        crumb="시스템"
        actions={
          <ButtonLink href="/admin/operators/new" variant="primary">
            계정 만들기
          </ButtonLink>
        }
      />
      <Suspense>
        <OperatorList />
      </Suspense>
    </>
  );
}

function OperatorList() {
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [API, search],
    queryFn: () => apiFetch<PagedResult<OperatorSummary>>(`${API}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <PagedList
      caption="운영자 계정"
      control={control}
      query={query}
      filters={[
        { name: 'keyword', label: '이름·이메일', placeholder: '검색어' },
        { name: 'role', label: '역할', options: [...OPERATOR_ROLES] },
        {
          name: 'active',
          label: '활성 여부',
          options: [
            { value: 'true', label: STATUS_LABELS.operator.ACTIVE },
            { value: 'false', label: STATUS_LABELS.operator.INACTIVE },
          ],
        },
      ]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'name', header: '이름', text: ({ name }) => name, href: ({ id }) => `/admin/operators/${id}` },
        { key: 'email', header: '이메일', text: ({ email }) => email },
        { key: 'roles', header: '역할', render: ({ roles }) => roleNames(roles) },
        { key: 'active', header: '상태', render: ({ active }) => <ActiveBadge active={active} /> },
        { key: 'otp', header: '2단계 인증', render: ({ otpEnrolled }) => <OtpBadge enrolled={otpEnrolled} /> },
        {
          key: 'lastLoginAt',
          header: '마지막 로그인',
          render: ({ lastLoginAt }) => (lastLoginAt ? formatAdminDateTime(lastLoginAt) : '-'),
        },
        { key: 'createdAt', header: '만든 날', render: ({ createdAt }) => formatAdminDateTime(createdAt).split(' ')[0] },
      ]}
      empty={<EmptyState message="조건에 맞는 운영자 계정이 없습니다." />}
    />
  );
}
