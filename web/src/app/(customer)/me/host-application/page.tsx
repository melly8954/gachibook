'use client';

import type { components } from '@gachibook/api-types';
import { formatBusinessNumber, formatDateTime, formatPhone } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { Check, Clock, Pause, TriangleAlert, type LucideIcon } from 'lucide-react';

import { LeaveScope } from '@/components/form/LeaveScope';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { BottomAction } from '@/components/member/BottomAction';
import { MemberOnly } from '@/components/member/MemberOnly';
import { Notice } from '@/components/member/Notice';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { AREAS } from '@/lib/area/area';
import { HOST_KIND_LABELS } from '@/lib/host/labels';

import { APPLICATION_API, HostApplicationForm, type HostApplication } from './HostApplicationForm';

/** C-14 입점 신청·상태 (005 FR-001, FR-004, FR-008) */
export default function Page() {
  return (
    <LeaveScope>
      <div className="mx-auto max-w-[760px]">
        <ScreenHeader title="호스트 입점 신청" parent={{ href: '/me', label: '내 정보' }} />
        <MemberOnly>{() => <Application />}</MemberOnly>
      </div>
    </LeaveScope>
  );
}

function Application() {
  const query = useQuery({
    queryKey: [APPLICATION_API],
    queryFn: () => apiFetch<HostApplication>(APPLICATION_API),
  });
  return (
    <QueryView query={query} fresh>
      {(application) => <State application={application} />}
    </QueryView>
  );
}

function State({ application }: { application: HostApplication }) {
  const { state, content, requestedAt, rejectReason } = application;
  switch (state) {
    case 'NONE':
      return (
        <div className="flex flex-col gap-6">
          <p className="text-text-muted">입점이 승인되면 호스트 센터에서 프로그램을 열 수 있어요.</p>
          <HostApplicationForm content={null} submitLabel="신청하기" />
        </div>
      );
    case 'REJECTED':
      return (
        <div className="flex flex-col gap-6">
          <div role="status" className="flex items-start gap-2 rounded-control bg-badge-yellow px-4 py-3 text-badge-yellow-text">
            <TriangleAlert aria-hidden className="mt-px size-5 shrink-0" />
            <div className="min-w-0 flex-1">
              <p className="font-bold">지난 신청이 반려됐어요.</p>
              <p className="wrap-anywhere whitespace-pre-line">사유: {rejectReason}</p>
              <p>내용을 고쳐서 다시 신청할 수 있어요.</p>
            </div>
          </div>
          <HostApplicationForm content={content} submitLabel="다시 신청하기" />
        </div>
      );
    case 'RESIGNED':
      return (
        <div className="flex flex-col gap-6">
          <Notice>
            <p className="font-bold">호스트를 그만뒀어요.</p>
            <p>보관해 둔 프로필을 채워 두었어요. 다시 신청해 승인되면 이어서 쓸 수 있어요.</p>
          </Notice>
          <HostApplicationForm content={content} submitLabel="다시 신청하기" />
        </div>
      );
    case 'PENDING':
      return (
        <div className="flex flex-col gap-6">
          <Status icon={Clock} tone="bg-badge-yellow text-badge-yellow-text" title="심사 중이에요">
            {requestedAt && `${formatDateTime(requestedAt)}에 신청했어요. `}
            결과는 알림으로 알려 드릴게요.
          </Status>
          {content && <Content content={content} />}
        </div>
      );
    case 'APPROVED':
      return (
        <>
          <Status icon={Check} tone="bg-badge-green text-badge-green-text" title="입점이 승인됐어요">
            이제 호스트 센터에서 프로그램을 열 수 있어요.
          </Status>
          <HostCenterLink />
        </>
      );
    case 'SUSPENDED':
      return (
        <>
          <Status icon={Pause} tone="bg-badge-gray text-badge-gray-text" title="활동이 정지됐어요">
            정지 사유와 지금 할 수 있는 일은 호스트 센터에서 볼 수 있어요.
          </Status>
          <HostCenterLink />
        </>
      );
  }
}

type StatusProps = { icon: LucideIcon; tone: string; title: string; children: React.ReactNode };

/** 양식 대신 지금 상태를 알리는 큰 안내 */
function Status({ icon: Icon, tone, title, children }: StatusProps) {
  return (
    <div className="flex flex-col items-center gap-3 pt-12 text-center">
      <span aria-hidden className={`flex size-18 items-center justify-center rounded-pill ${tone}`}>
        <Icon className="size-7" />
      </span>
      <h2 className="text-display">{title}</h2>
      <p className="text-text-muted">{children}</p>
    </div>
  );
}

/** 심사 중인 신청의 내용 */
function Content({ content }: { content: components['schemas']['HostInfoView'] }) {
  const items = [
    ['구분', HOST_KIND_LABELS[content.kind]],
    ['활동명', content.activityName],
    ['소개', content.intro],
    ['연락처', formatPhone(content.phone)],
    ['상호', content.businessName],
    ['사업자등록번호', content.businessNumber && formatBusinessNumber(content.businessNumber)],
  ].filter(([, value]) => value);
  return (
    <dl className="grid grid-cols-[112px_1fr] gap-3 rounded-card border border-divider bg-card p-4">
      {items.map(([label, value]) => (
        <div key={label} className="contents">
          <dt className="text-text-muted">{label}</dt>
          <dd className="wrap-anywhere whitespace-pre-line">{value}</dd>
        </div>
      ))}
    </dl>
  );
}

function HostCenterLink() {
  return (
    <div className="mt-6 md:flex md:justify-center">
      <BottomAction>
        <ButtonLink variant="primary" href={AREAS.host.home}>
          호스트 센터로 가기
        </ButtonLink>
      </BottomAction>
    </div>
  );
}
