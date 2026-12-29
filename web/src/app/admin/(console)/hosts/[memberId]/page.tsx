'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { CircleAlert, UserRound } from 'lucide-react';
import Link from 'next/link';
import { useParams } from 'next/navigation';
import { Suspense, useState } from 'react';

import { AccessNotice } from '@/components/admin/AccessNotice';
import { HostBadge, hostInfoFacts, NameHistory } from '@/components/admin/hostParts';
import { Facts, LongText, Panel } from '@/components/admin/Panel';
import { Photo } from '@/components/display/Photo';
import { PROGRAM_TONES } from '@/components/display/programStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { ReasonDialog } from '@/components/feedback/ReasonDialog';
import { PageHeader } from '@/components/layout/PageHeader';
import { DataTable } from '@/components/list/DataTable';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { adminMemberPath, adminProgramPath } from '@/lib/admin/operations';
import { useProcess } from '@/lib/api/useProcess';
import { apiFetch } from '@/lib/api/client';
import { toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

type HostDetail = components['schemas']['HostDetail'];
type HostProgram = components['schemas']['HostProgramItem'];

const ACTION_LABELS = { SUSPENDED: '정지', RELEASED: '해제' };
const PROGRAMS_SPEC: ListSpec = { filters: [], sorts: [{ value: 'createdAt,desc', label: '등록일 최신순' }] };

const programsApi = (api: string) => `${api}/programs`;

/** A-07 호스트 상세 (005 FR-003, FR-006) */
export default function Page() {
  const { memberId } = useParams<{ memberId: string }>();
  const api = `/api/admin/hosts/${encodeURIComponent(memberId)}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<HostDetail>(api) });
  return (
    <QueryView query={query} fresh>
      {(host) => <Host key={api} api={api} host={host} />}
    </QueryView>
  );
}

function Host({ api, host }: { api: string; host: HostDetail }) {
  const [suspending, setSuspending] = useState(false);
  const { run, pending } = useProcess<'suspension' | 'release'>({
    reload: [api, programsApi(api)],
    statusLabels: STATUS_LABELS.host,
  });
  const { activityName, memberName, status, suspensions, publicProgramCount } = host;
  // 이력은 최신순이라 정지 중이면 맨 앞이 지금의 정지
  const suspension = status === 'SUSPENDED' ? suspensions[0] : undefined;

  return (
    <>
      <PageHeader
        title={activityName}
        crumb="백오피스"
        back={{ href: '/admin/hosts', label: '호스트' }}
        actions={
          <>
            {status === 'ACTIVE' && (
              <Button disabled={pending !== null} onClick={() => setSuspending(true)}>
                활동 정지
              </Button>
            )}
            {status === 'SUSPENDED' && (
              <Button
                disabled={pending !== null}
                loading={pending === 'release'}
                onClick={() => void run('release', `${api}/suspension-release`, '활동 정지를 해제했습니다.')}
              >
                정지 해제
              </Button>
            )}
          </>
        }
      />
      <AccessNotice kind="detail" />
      <div className="flex flex-col gap-5">
        {suspension && (
          <section
            aria-label="활동 정지 안내"
            className="flex items-start gap-3 rounded-admin-card border border-error bg-card px-4 py-3"
          >
            <CircleAlert aria-hidden className="size-5 shrink-0 text-error" />
            <div>
              <p className="font-bold">활동 정지 중입니다.</p>
              <p>
                <LongText>{`사유: ${suspension.reason}`}</LongText>
              </p>
            </div>
          </section>
        )}
        <Panel title="호스트 정보">
          <div className="flex items-start gap-6">
            <Photo
              src={host.profileImage?.url}
              alt="프로필 사진"
              icon={UserRound}
              className="size-24 shrink-0 rounded-admin-card"
            />
            <div className="min-w-0 flex-1">
              <Facts
                items={[
                  ['상태', <HostBadge key="status" status={status} />],
                  [
                    '회원 이름',
                    <Link key="member" href={adminMemberPath(host.memberId)} className="wrap-anywhere text-primary">
                      {memberName}
                    </Link>,
                  ],
                  ['승인일', formatAdminDateTime(host.approvedAt).split(' ')[0]],
                  ...hostInfoFacts(host),
                ]}
              />
            </div>
          </div>
        </Panel>
        <section aria-labelledby="host-programs">
          <h2 id="host-programs" className="text-admin-title">
            프로그램
          </h2>
          <Suspense>
            <HostPrograms api={programsApi(api)} />
          </Suspense>
        </section>
        <Panel title="정지·해제 이력">
          {suspensions.length === 0 ? (
            <p className="text-text-muted">정지한 적이 없습니다.</p>
          ) : (
            <DataTable
              caption="정지·해제 이력"
              rows={suspensions}
              rowKey={({ createdAt }) => createdAt}
              columns={[
                { key: 'createdAt', header: '처리 시각', render: ({ createdAt }) => formatAdminDateTime(createdAt) },
                { key: 'action', header: '처리', render: ({ action }) => ACTION_LABELS[action] },
                { key: 'reason', header: '사유', text: ({ reason }) => reason ?? '-' },
                { key: 'operator', header: '처리한 운영자', text: ({ operatorName }) => operatorName },
              ]}
            />
          )}
        </Panel>
        <Panel title="활동명 변경 이력">
          <NameHistory items={host.nameHistory} />
        </Panel>
      </div>
      <ReasonDialog
        // 정지했으면 쓰던 사유를 비움
        key={suspensions.length}
        open={suspending}
        title="활동 정지"
        reasonLabel="정지 사유"
        confirmLabel="활동 정지"
        pending={pending === 'suspension'}
        onConfirm={(reason) =>
          void run('suspension', `${api}/suspension`, '호스트의 활동을 정지했습니다.', { json: { reason } }).finally(() =>
            setSuspending(false),
          )
        }
        onClose={() => setSuspending(false)}
      >
        <p className="font-bold text-text">
          <LongText>{`${activityName} (${memberName})`}</LongText>
        </p>
        {publicProgramCount > 0 && (
          <p className="font-bold text-text">
            {`공개 프로그램 ${publicProgramCount.toLocaleString('ko-KR')}개가 비공개로 바뀝니다.`}
          </p>
        )}
        <p>
          프로그램 등록·공개와 일정 추가를 할 수 없습니다. 기존 예약의 처리와 일정 취소는 할 수
          있습니다. 사유는 호스트 센터에 보입니다.
        </p>
      </ReasonDialog>
    </>
  );
}

function HostPrograms({ api }: { api: string }) {
  const control = useListParams(PROGRAMS_SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [api, search],
    queryFn: () => apiFetch<PagedResult<HostProgram>>(`${api}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <PagedList
      caption="프로그램"
      control={control}
      query={query}
      filters={[]}
      rowKey={({ id }) => id}
      columns={[
        { key: 'title', header: '제목', text: ({ title }) => title, href: ({ id }) => adminProgramPath(id) },
        {
          key: 'status',
          header: '상태',
          render: ({ status }) => <StatusBadge tone={PROGRAM_TONES[status]} label={STATUS_LABELS.program[status]} />,
        },
        { key: 'createdAt', header: '등록일', render: ({ createdAt }) => formatAdminDateTime(createdAt).split(' ')[0] },
      ]}
      empty={<EmptyState message="등록한 프로그램이 없습니다." />}
    />
  );
}
