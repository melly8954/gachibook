import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatBusinessNumber, formatPhone, STATUS_LABELS } from '@gachibook/shared';

import { HOST_REVIEW_TONES, HOST_TONES } from '@/components/display/hostStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { DataTable } from '@/components/list/DataTable';
import { HOST_KIND_LABELS } from '@/lib/host/labels';

import { LongText } from './Panel';

type Schemas = components['schemas'];

/** 심사 상태 */
export const HostReviewBadge = ({ status }: Pick<Schemas['HostReviewSummary'], 'status'>) => (
  <StatusBadge tone={HOST_REVIEW_TONES[status]} label={STATUS_LABELS.hostReview[status]} />
);

/** 호스트 상태 */
export const HostBadge = ({ status }: Pick<Schemas['HostSummary'], 'status'>) => (
  <StatusBadge tone={HOST_TONES[status]} label={STATUS_LABELS.host[status]} />
);

/** 호스트 정보의 이름과 값. 심사 상세와 호스트 상세가 함께 쓴다 */
export function hostInfoFacts(info: Schemas['HostInfoView']): [string, React.ReactNode][] {
  return [
    ['활동명', <LongText key="activityName">{info.activityName}</LongText>],
    ['구분', HOST_KIND_LABELS[info.kind]],
    ...(info.businessName ? [['상호', <LongText key="name">{info.businessName}</LongText>] as [string, React.ReactNode]] : []),
    ...(info.businessNumber
      ? [['사업자등록번호', formatBusinessNumber(info.businessNumber)] as [string, React.ReactNode]]
      : []),
    ['연락처', formatPhone(info.phone)],
    ['소개', <LongText key="intro">{info.intro}</LongText>],
  ];
}

/** 승인된 활동명 변경의 이력 (005 FR-006) */
export function NameHistory({ items }: { items: Schemas['NameHistoryItem'][] }) {
  if (items.length === 0) {
    return <p className="text-text-muted">활동명을 바꾼 적이 없습니다.</p>;
  }
  return (
    <DataTable
      caption="활동명 변경 이력"
      rows={items}
      rowKey={({ reviewedAt }) => reviewedAt}
      columns={[
        { key: 'reviewedAt', header: '승인 시각', render: ({ reviewedAt }) => formatAdminDateTime(reviewedAt) },
        { key: 'previous', header: '이전 활동명', text: ({ previousActivityName }) => previousActivityName },
        { key: 'next', header: '바꾼 활동명', text: ({ activityName }) => activityName },
        { key: 'operator', header: '처리한 운영자', text: ({ operatorName }) => operatorName },
      ]}
    />
  );
}
