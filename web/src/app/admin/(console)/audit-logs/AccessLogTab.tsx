'use client';

import type { components } from '@gachibook/api-types';
import { ACCESS_KIND_LABELS, AUDIT_SCREEN_LABELS, formatAdminDateTime } from '@gachibook/shared';

import { Facts, LongText } from '@/components/admin/Panel';
import { PagedList } from '@/components/list/PagedList';
import { toOptions } from '@/lib/list/toOptions';

import { memberLabel, NO_LOGS, operatorLabel, PERIOD_FILTERS, useOperatorFilter } from './auditParts';
import { useAuditList } from './useAuditList';

type AccessLog = components['schemas']['AccessLogItem'];

const API = '/api/admin/access-logs';
const CONDITIONS = ['actorType', 'operatorId', 'host', 'screen', 'kind', 'target'];

/** 본 사람. 로그인 실패는 입력한 이메일이다 */
function actorLabel({ host, operatorName, operatorEmail, loginEmail }: AccessLog): string {
  if (host) {
    return memberLabel(host);
  }
  return operatorName && operatorEmail ? operatorLabel(operatorName, operatorEmail) : (loginEmail ?? '-');
}

const exportLabel = ({ original, resultCount }: AccessLog) =>
  `${original ? '원본' : '가린 파일'} ${(resultCount ?? 0).toLocaleString('ko-KR')}건`;

const conditionsLabel = ({ conditions }: AccessLog) =>
  conditions.map(({ label, value }) => `${label}: ${value}`).join(', ');

/** 본 회원, 내려받은 건수, 찾은 조건 */
function targetLabel(log: AccessLog): string {
  const [first, ...others] = log.subjects;
  const parts = [
    first && memberLabel(first) + (others.length > 0 ? ` 외 ${others.length.toLocaleString('ko-KR')}명` : ''),
    log.kind === 'EXPORT' && exportLabel(log),
    conditionsLabel(log),
  ];
  return parts.filter(Boolean).join(' · ') || '-';
}

/** 접근 기록 (012 FR-002, FR-003, FR-012) */
export function AccessLogTab() {
  const { control, query } = useAuditList<AccessLog>(API, CONDITIONS);
  return (
    <PagedList
      caption="접근 기록"
      control={control}
      query={query}
      filters={[
        ...PERIOD_FILTERS,
        { name: 'actorType', label: '본 사람의 종류', options: toOptions({ OPERATOR: '운영자', HOST: '호스트' }) },
        useOperatorFilter(),
        { name: 'host', label: '호스트', placeholder: '회원 번호, 활동명' },
        { name: 'screen', label: '화면', options: toOptions(AUDIT_SCREEN_LABELS) },
        { name: 'kind', label: '종류', options: toOptions(ACCESS_KIND_LABELS) },
        { name: 'target', label: '대상', placeholder: '회원 번호, 이름' },
      ]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'createdAt', header: '시각', render: ({ createdAt }) => formatAdminDateTime(createdAt) },
        { key: 'actor', header: '본 사람', text: actorLabel },
        { key: 'screen', header: '화면', render: ({ screen }) => (screen ? AUDIT_SCREEN_LABELS[screen] : '-') },
        { key: 'kind', header: '종류', render: ({ kind }) => ACCESS_KIND_LABELS[kind] },
        { key: 'target', header: '대상·조건', text: targetLabel },
        { key: 'client', header: '접속 위치', render: ({ clientAddress }) => clientAddress },
      ]}
      expansion={{
        isExpandable: ({ kind, subjects }) => kind === 'EXPORT' || subjects.length > 1,
        rowLabel: actorLabel,
        render: (log) => <Details log={log} />,
      }}
      empty={NO_LOGS}
    />
  );
}

function Details({ log }: { log: AccessLog }) {
  if (log.kind === 'EXPORT') {
    return (
      <Facts
        items={[
          ['내려받은 것', exportLabel(log)],
          ['조건', <LongText key="conditions">{conditionsLabel(log) || '-'}</LongText>],
          ['사유', <LongText key="reason">{log.reason ?? '-'}</LongText>],
        ]}
      />
    );
  }
  return (
    <ul aria-label="본 회원" className="flex max-h-80 flex-wrap gap-x-6 gap-y-2 overflow-y-auto">
      {log.subjects.map((member) => (
        <li key={member.memberId}>{memberLabel(member)}</li>
      ))}
    </ul>
  );
}
