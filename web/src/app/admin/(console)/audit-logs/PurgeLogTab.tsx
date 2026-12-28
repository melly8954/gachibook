'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime } from '@gachibook/shared';

import { PagedList } from '@/components/list/PagedList';

import { NO_LOGS, PERIOD_FILTERS } from './auditParts';
import { useAuditList } from './useAuditList';

/** 파기 기록 (012 FR-004) */
export function PurgeLogTab() {
  const { control, query } = useAuditList<components['schemas']['PurgeLogItem']>('/api/admin/purge-logs', ['memberId']);
  return (
    <PagedList
      caption="파기 기록"
      control={control}
      query={query}
      filters={[...PERIOD_FILTERS, { name: 'memberId', label: '회원 번호', placeholder: '숫자', digits: true }]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'createdAt', header: '시각', render: ({ createdAt }) => formatAdminDateTime(createdAt) },
        // 이름은 이미 지웠음
        { key: 'member', header: '대상', render: ({ memberId }) => `회원 ${memberId}` },
        {
          key: 'items',
          header: '지운 항목',
          // 무엇을 지웠는지가 이 기록의 전부라 줄이지 않음
          render: ({ items }) => <span className="block min-w-60 py-2 whitespace-normal">{items.join(', ')}</span>,
        },
        { key: 'reason', header: '사유', text: ({ reason }) => reason },
        { key: 'processedBy', header: '처리 주체', render: ({ processedBy }) => processedBy },
      ]}
      empty={NO_LOGS}
    />
  );
}
