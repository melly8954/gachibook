'use client';

import { formatAdminDateTime, NOTICE_AUDIENCE_LABELS, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { NOTICE_TONES } from '@/components/display/noticeStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { NOTICES_API, NOTICES_PATH, type AdminNoticeSummary } from '@/components/notice/adminNotice';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { isInitialFilters, toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

const SPEC: ListSpec = {
  filters: ['audience', 'status', 'operational', 'keyword'],
  sorts: [{ value: 'publishAt,desc', label: '게시 시각 최신순' }],
};

/** A-18 공지 목록 (010 FR-003) */
export default function Page() {
  return (
    <>
      <PageHeader title="공지" crumb="CMS" actions={<NewNoticeLink />} />
      <Suspense>
        <NoticeList />
      </Suspense>
    </>
  );
}

function NewNoticeLink() {
  return (
    <ButtonLink href={`${NOTICES_PATH}/new`} variant="primary">
      공지 작성
    </ButtonLink>
  );
}

function NoticeList() {
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [NOTICES_API, search],
    queryFn: () => apiFetch<PagedResult<AdminNoticeSummary>>(`${NOTICES_API}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <PagedList
      caption="공지"
      control={control}
      query={query}
      filters={[
        { name: 'audience', label: '대상', options: toOptions(NOTICE_AUDIENCE_LABELS) },
        { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.notice) },
        { name: 'operational', label: '운영 안내', options: toOptions({ true: '해당', false: '해당 없음' }) },
        { name: 'keyword', label: '제목', placeholder: '검색어' },
      ]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'title', header: '제목', text: ({ title }) => title, href: ({ id }) => `${NOTICES_PATH}/${id}` },
        { key: 'audience', header: '대상', render: ({ audience }) => NOTICE_AUDIENCE_LABELS[audience] },
        { key: 'pinned', header: '상단 고정', render: ({ pinned }) => (pinned ? '고정' : '-') },
        { key: 'operational', header: '운영 안내', render: ({ operational }) => (operational ? '해당' : '-') },
        {
          key: 'status',
          header: '상태',
          render: ({ status }) => <StatusBadge tone={NOTICE_TONES[status]} label={STATUS_LABELS.notice[status]} />,
        },
        {
          key: 'publishAt',
          header: '게시 시각',
          render: ({ publishAt }) => (publishAt ? formatAdminDateTime(publishAt) : '-'),
        },
      ]}
      empty={
        isInitialFilters(control.params, SPEC) ? (
          <EmptyState message="아직 작성한 공지가 없습니다." action={<NewNoticeLink />} />
        ) : (
          <EmptyState message="조건에 맞는 공지가 없습니다." />
        )
      }
    />
  );
}
