'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatPhone, TERMS_KINDS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Suspense } from 'react';

import { AccessNotice } from '@/components/admin/AccessNotice';
import { HostBadge, HostReviewBadge } from '@/components/admin/hostParts';
import { MemberBadge } from '@/components/admin/MemberBadge';
import { Facts, LongText, Panel } from '@/components/admin/Panel';
import { BookedProgramTitle, BookingBadge } from '@/components/booking/BookingBadge';
import { PageHeader } from '@/components/layout/PageHeader';
import { DataTable } from '@/components/list/DataTable';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { QueryView } from '@/components/list/QueryView';
import { ButtonLink } from '@/components/ui/Button';
import { ADMIN_MEMBERS_API, ADMIN_MEMBERS_PATH, adminBookingPath, adminHostPath } from '@/lib/admin/operations';
import { apiFetch } from '@/lib/api/client';
import { scheduleLabel } from '@/lib/host/bookings';
import type { ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

type Member = components['schemas']['AdminMemberDetail'];
type Booking = components['schemas']['MemberBookingItem'];

const BOOKINGS_SPEC: ListSpec = { filters: [], sorts: [{ value: '', label: '신청 최신순' }] };

export function MemberDetail({ id }: { id: string }) {
  const api = `${ADMIN_MEMBERS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Member>(api) });
  return (
    <QueryView query={query}>
      {(member) => (
        <>
          <PageHeader title={member.name} crumb="백오피스" back={{ href: ADMIN_MEMBERS_PATH, label: '회원' }} />
          <AccessNotice kind="detail" />
          <div className="flex flex-col gap-5">
            <div className="grid grid-cols-2 items-start gap-5">
              <BasicInfo member={member} />
              <Panel title="입점 상태">
                <div className="flex flex-wrap items-center gap-3">
                  <HostState state={member.hostState} />
                  {member.hostRecorded && <ButtonLink href={adminHostPath(member.memberId)}>호스트 상세</ButtonLink>}
                </div>
              </Panel>
            </div>
            <section aria-labelledby="member-bookings">
              <h2 id="member-bookings" className="text-admin-title">
                예약 이력
              </h2>
              <Suspense>
                <Bookings api={`${api}/bookings`} />
              </Suspense>
            </section>
            <Panel title="약관 동의 기록">
              {member.consents.length === 0 ? (
                <p className="text-text-muted">동의한 약관이 없습니다.</p>
              ) : (
                <DataTable
                  caption="약관 동의 기록"
                  rows={member.consents}
                  rowKey={({ type, versionNo }) => `${type}-${versionNo}`}
                  columns={[
                    {
                      key: 'type',
                      header: '약관',
                      text: ({ type }) => TERMS_KINDS.find((kind) => kind.type === type)?.label ?? '',
                    },
                    { key: 'version', header: '버전', render: ({ versionNo }) => `v${versionNo}` },
                    { key: 'consentedAt', header: '동의 시각', render: ({ consentedAt }) => formatAdminDateTime(consentedAt) },
                  ]}
                />
              )}
            </Panel>
          </div>
        </>
      )}
    </QueryView>
  );
}

function BasicInfo({ member }: { member: Member }) {
  const { deletionScheduledAt, withdrawnAt } = member;
  return (
    <Panel title="기본 정보">
      <Facts
        items={[
          ['회원 번호', member.memberId],
          ['이름', <LongText key="name">{member.name}</LongText>],
          ['이메일', <LongText key="email">{member.email}</LongText>],
          ['연락처', formatPhone(member.phone)],
          ['가입일', formatAdminDateTime(member.joinedAt).split(' ')[0]],
          ['상태', <MemberBadge key="status" status={member.status} />],
          ...(withdrawnAt ? [['탈퇴 신청 시각', formatAdminDateTime(withdrawnAt)] as [string, string]] : []),
          ...(deletionScheduledAt
            ? [['삭제 예정일', formatAdminDateTime(deletionScheduledAt).split(' ')[0]] as [string, string]]
            : []),
        ]}
      />
    </Panel>
  );
}

/** 입점 신청부터 호스트까지의 상태 (005 FR-001) */
function HostState({ state }: { state: Member['hostState'] }) {
  switch (state) {
    case 'NONE':
      return <p className="text-text-muted">입점 신청 내역이 없습니다.</p>;
    case 'PENDING':
    case 'REJECTED':
      return <HostReviewBadge status={state} />;
    case 'APPROVED':
      return <HostBadge status="ACTIVE" />;
    default:
      return <HostBadge status={state} />;
  }
}

function Bookings({ api }: { api: string }) {
  const control = useListParams(BOOKINGS_SPEC);
  const { page, size } = control.params;
  const search = new URLSearchParams({ page: String(page), size: String(size) }).toString();
  const query = useQuery({
    queryKey: [api, search],
    queryFn: () => apiFetch<PagedResult<Booking>>(`${api}?${search}`),
    placeholderData: keepPreviousData,
  });
  return (
    <PagedList
      caption="예약 이력"
      control={control}
      query={query}
      filters={[]}
      rowKey={({ id }) => id}
      columns={[
        {
          key: 'number',
          header: '예약 번호',
          text: ({ bookingNumber }) => bookingNumber,
          href: ({ id }) => adminBookingPath(id),
        },
        {
          key: 'program',
          header: '프로그램',
          render: ({ programTitle, programDeleted }) => <BookedProgramTitle title={programTitle} deleted={programDeleted} />,
        },
        { key: 'schedule', header: '첫 회차 일시', render: scheduleLabel },
        { key: 'people', header: '인원', align: 'right', render: ({ people }) => `${people.toLocaleString('ko-KR')}명` },
        { key: 'status', header: '상태', render: ({ status }) => <BookingBadge status={status} /> },
        { key: 'requestedAt', header: '신청 시각', render: ({ requestedAt }) => formatAdminDateTime(requestedAt) },
      ]}
      empty={<EmptyState message="예약한 적이 없습니다." />}
    />
  );
}
