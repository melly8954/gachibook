'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useParams } from 'next/navigation';
import { useState } from 'react';

import { AccessNotice } from '@/components/admin/AccessNotice';
import { hostInfoFacts, HostReviewBadge, NameHistory } from '@/components/admin/hostParts';
import { PENDING_COUNT_API } from '@/components/admin/HostReviewCount';
import { Facts, LongText, Panel } from '@/components/admin/Panel';
import { ConflictNotice } from '@/components/feedback/ConflictNotice';
import { ReasonDialog } from '@/components/feedback/ReasonDialog';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { useProcess } from '@/lib/api/useProcess';
import { apiFetch } from '@/lib/api/client';
import { REVIEW_TYPE_LABELS } from '@/lib/host/labels';

type HostReviewDetail = components['schemas']['HostReviewDetail'];

const REJECT_RESULT = {
  ONBOARDING: '입점 신청을 반려합니다. 사유는 신청한 회원에게 보이고, 회원은 다시 신청할 수 있습니다.',
  NAME_CHANGE: '활동명 변경을 반려합니다. 기존 활동명이 그대로 남고, 사유는 호스트에게 보입니다.',
};

/** A-05 입점 신청 상세 (005 FR-002, FR-006) */
export default function Page() {
  const { id } = useParams<{ id: string }>();
  const api = `/api/admin/host-reviews/${encodeURIComponent(id)}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<HostReviewDetail>(api) });
  return (
    // 전에 받아 둔 버전으로 처리하면 충돌하므로 새로 받은 뒤에 보임
    <QueryView query={query} fresh>
      {(review) => <Review key={api} api={api} review={review} />}
    </QueryView>
  );
}

function Review({ api, review }: { api: string; review: HostReviewDetail }) {
  const [rejecting, setRejecting] = useState(false);
  const { run, pending, conflict, reloadLatest } = useProcess<'approval' | 'rejection'>({
    reload: [api, PENDING_COUNT_API],
    statusLabels: STATUS_LABELS.hostReview,
  });
  const { type, status, version, content, activityName, previousActivityName, nameHistory, rejectReason } = review;
  const typeLabel = REVIEW_TYPE_LABELS[type];

  return (
    <>
      <PageHeader
        title={`${typeLabel} 상세`}
        crumb="백오피스"
        back={{ href: '/admin/host-reviews', label: '입점 신청' }}
        actions={
          status === 'PENDING' && (
            <>
              <Button disabled={pending !== null} onClick={() => setRejecting(true)}>
                반려
              </Button>
              <Button
                variant="primary"
                disabled={pending !== null}
                loading={pending === 'approval'}
                onClick={() => void run('approval', `${api}/approval`, `${typeLabel}을 승인했습니다.`, { json: { version } })}
              >
                승인
              </Button>
            </>
          )
        }
      />
      <AccessNotice kind="detail" />
      <div className="flex flex-col gap-5">
        {conflict && (
          <ConflictNotice
            error={conflict}
            modified={{
              title: '심사하는 동안 요청 내용이 바뀌었습니다.',
              body: '처리하지 않았습니다. 최신 내용을 확인한 뒤 다시 처리하십시오.',
            }}
            loading={pending === 'reload'}
            onReload={() => void reloadLatest()}
          />
        )}
        <Panel title="요청">
          <Facts
            items={[
              ['종류', review.returning ? `${typeLabel} (다시 입점)` : typeLabel],
              ['상태', <HostReviewBadge key="status" status={status} />],
              ...(rejectReason
                ? [['반려 사유', <LongText key="reason">{rejectReason}</LongText>] as [string, React.ReactNode]]
                : []),
              ['회원 이름', <LongText key="member">{review.memberName}</LongText>],
              ['요청 시각', formatAdminDateTime(review.requestedAt)],
            ]}
          />
        </Panel>
        {content && (
          <Panel title="신청 내용">
            <Facts items={hostInfoFacts(content)} />
          </Panel>
        )}
        {type === 'NAME_CHANGE' && (
          <>
            <Panel title="활동명">
              <Facts
                items={[
                  // 처리한 뒤에는 요청할 때의 이름이 지금 이름이 아닐 수 있음
                  [
                    status === 'PENDING' ? '현재 활동명' : '이전 활동명',
                    <LongText key="previous">{previousActivityName ?? ''}</LongText>,
                  ],
                  ['요청한 활동명', <LongText key="next">{activityName ?? ''}</LongText>],
                ]}
              />
            </Panel>
            <Panel title="활동명 변경 이력">
              <NameHistory items={nameHistory ?? []} />
            </Panel>
          </>
        )}
      </div>
      <ReasonDialog
        // 처리했거나 내용이 바뀌었으면 쓰던 사유를 비움
        key={`${status}-${version}`}
        open={rejecting}
        title={`${typeLabel} 반려`}
        reasonLabel="반려 사유"
        confirmLabel="반려"
        pending={pending === 'rejection'}
        onConfirm={(reason) =>
          void run('rejection', `${api}/rejection`, `${typeLabel}을 반려했습니다.`, {
            json: { version, reason },
          }).finally(() => setRejecting(false))
        }
        onClose={() => setRejecting(false)}
      >
        <p className="font-bold text-text">
          <LongText>{content?.activityName ?? `${previousActivityName} → ${activityName}`}</LongText>
        </p>
        <p>{REJECT_RESULT[type]}</p>
      </ReasonDialog>
    </>
  );
}
