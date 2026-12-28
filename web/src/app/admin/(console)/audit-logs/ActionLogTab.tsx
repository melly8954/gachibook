'use client';

import type { components } from '@gachibook/api-types';
import { AUDIT_ACTION_LABELS, formatAdminDateTime } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';

import { LongText } from '@/components/admin/Panel';
import { PagedList } from '@/components/list/PagedList';
import { QueryView } from '@/components/list/QueryView';
import { apiFetch } from '@/lib/api/client';
import { toOptions } from '@/lib/list/toOptions';

import { ACTION_LOGS_API, memberLabel, NO_LOGS, operatorLabel, PERIOD_FILTERS, useOperatorFilter } from './auditParts';
import { useAuditList } from './useAuditList';

type Schemas = components['schemas'];
type ActionLog = Schemas['AuditLogItem'];

// 012 FR-009
const ERASED = '탈퇴한 회원의 정보라 지웠습니다.';

const targetLabel = ({ member, targetName }: ActionLog) => (member ? memberLabel(member) : (targetName ?? '-'));

/** 작업 기록 (012 FR-001) */
export function ActionLogTab() {
  const { control, query } = useAuditList<ActionLog>(ACTION_LOGS_API, ['operatorId', 'action', 'target']);
  return (
    <PagedList
      caption="작업 기록"
      control={control}
      query={query}
      filters={[
        ...PERIOD_FILTERS,
        { name: 'action', label: '작업 종류', options: toOptions(AUDIT_ACTION_LABELS) },
        useOperatorFilter(),
        { name: 'target', label: '대상', placeholder: '회원 번호, 이름, 제목' },
      ]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'createdAt', header: '시각', render: ({ createdAt }) => formatAdminDateTime(createdAt) },
        {
          key: 'operator',
          header: '운영자',
          text: ({ operatorName, operatorEmail }) => operatorLabel(operatorName, operatorEmail),
        },
        { key: 'action', header: '작업', render: ({ action }) => AUDIT_ACTION_LABELS[action] },
        { key: 'target', header: '대상', text: targetLabel },
        { key: 'reason', header: '사유', text: ({ reason, erased }) => (erased ? ERASED : (reason ?? '-')) },
        { key: 'client', header: '접속 위치', render: ({ clientAddress }) => clientAddress },
      ]}
      expansion={{
        isExpandable: () => true,
        rowLabel: targetLabel,
        render: ({ id }) => <Changes id={id} />,
      }}
      empty={NO_LOGS}
    />
  );
}

/** 바꾸기 전과 후의 값. 약관 본문처럼 길 수 있어 펼칠 때 읽는다 */
function Changes({ id }: { id: number }) {
  const api = `${ACTION_LOGS_API}/${id}/changes`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Schemas['AuditLogChanges']>(api) });
  return (
    <QueryView query={query} section loading={<p className="text-text-muted">불러오는 중입니다.</p>}>
      {({ erased, changes }) => {
        if (erased || changes.length === 0) {
          return <p className="text-text-muted">{erased ? ERASED : '바뀐 값이 없습니다.'}</p>;
        }
        return (
          // 키보드로도 스크롤할 수 있게 초점을 받음
          <div role="group" aria-label="바뀐 값" tabIndex={0} className="max-h-80 overflow-y-auto">
            <div className="grid grid-cols-2 gap-x-6 gap-y-2">
              <p className="text-admin-caption font-bold text-text-muted">바꾸기 전</p>
              <p className="text-admin-caption font-bold text-text-muted">바꾼 후</p>
              {changes.map(({ label, before, after }) => (
                <div key={label} className="contents">
                  <LongText>{`${label}: ${before ?? '-'}`}</LongText>
                  <LongText>{`${label}: ${after ?? '-'}`}</LongText>
                </div>
              ))}
            </div>
          </div>
        );
      }}
    </QueryView>
  );
}
