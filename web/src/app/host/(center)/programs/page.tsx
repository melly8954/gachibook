'use client';

import type { components } from '@gachibook/api-types';
import {
  type ApiClientError,
  formatAdminDateTime,
  formatPrice,
  PROGRAM_LABELS,
  STATUS_LABELS,
} from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { Suspense, useState } from 'react';

import { Photo } from '@/components/display/Photo';
import { PROGRAM_TONES } from '@/components/display/programStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice } from '@/components/feedback/ConflictNotice';
import { useMyHost } from '@/components/host/HostCenter';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { TruncatedText } from '@/components/list/TruncatedText';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { programApi, programPath, PROGRAMS_API, PROGRAMS_PATH, type ProgramDetail } from '@/lib/host/programs';
import { isInitialFilters, toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type ProgramSummary = components['schemas']['ProgramSummary'];

const SPEC: ListSpec = {
  filters: ['status', 'title'],
  sorts: [{ value: 'updatedAt,desc', label: '수정일 최신순' }],
};

const DELETE_BLOCKED: Record<string, string> = {
  PUBLIC: '공개 중인 프로그램은 삭제할 수 없어요. 먼저 비공개로 바꿔 주세요.',
  ACTIVE_BOOKING: '진행 중인 예약이 있어 삭제할 수 없어요. 예약이 모두 끝난 뒤에 다시 시도해 주세요.',
  DRAFT_HAS_SCHEDULE: '일정이 남아 있어 삭제할 수 없어요. 일정을 먼저 삭제해 주세요.',
};

/** 006 FR-010: 삭제할 수 없는 이유마다 먼저 할 일을 알림 */
function deleteBlockedMessage({ code, details }: ApiClientError): string | null {
  const [reason] = (details as { reasons?: string[] } | null)?.reasons ?? [];
  return code === 'PROGRAM_DELETE_BLOCKED' ? (DELETE_BLOCKED[reason] ?? null) : null;
}

/** H-03 프로그램 목록 (006 FR-005, FR-010, FR-011) */
export default function Page() {
  return (
    <>
      <PageHeader title="프로그램" crumb="호스트 센터" actions={<NewProgramLink />} />
      <Suspense>
        <ProgramList />
      </Suspense>
    </>
  );
}

// 005 FR-003: 정지 중에는 새로 만들 수 없음
const useSuspended = () => Boolean(useMyHost()?.suspension);

function NewProgramLink() {
  return (
    <ButtonLink href={`${PROGRAMS_PATH}/new`} variant="primary" disabled={useSuspended()}>
      프로그램 등록
    </ButtonLink>
  );
}

function ProgramList() {
  const router = useRouter();
  const suspended = useSuspended();
  const control = useListParams(SPEC);
  const search = toApiQuery(control.params);
  const query = useQuery({
    queryKey: [PROGRAMS_API, search],
    queryFn: () => apiFetch<PagedResult<ProgramSummary>>(`${PROGRAMS_API}?${search}`),
    placeholderData: keepPreviousData,
  });
  const [deleting, setDeleting] = useState<ProgramSummary | null>(null);
  const { run, pending, conflict, reloadLatest } = useProcess<'copy' | 'delete'>({
    reload: [PROGRAMS_API],
    statusLabels: STATUS_LABELS.program,
  });

  const copy = async ({ id }: ProgramSummary) => {
    const copied = await run<ProgramDetail>('copy', `${programApi(id)}/copy`, '프로그램을 복제했어요.');
    if (copied) {
      router.push(programPath(copied.data.id));
    }
  };

  const remove = async ({ id, version }: ProgramSummary) => {
    await run('delete', `${programApi(id)}?version=${version}`, '프로그램을 삭제했어요.', {
      method: 'DELETE',
      toMessage: deleteBlockedMessage,
    });
    setDeleting(null);
  };

  return (
    <>
      {conflict && (
        <div className="mb-4">
          <ConflictNotice
            error={conflict}
            modified={{ title: '그사이 내용이 바뀌었어요.', body: '최신 내용을 확인한 뒤 다시 시도해 주세요.' }}
            loading={pending === 'reload'}
            onReload={() => void reloadLatest()}
          />
        </div>
      )}
      <PagedList
        caption="프로그램"
        control={control}
        query={query}
        filters={[
          { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.program) },
          { name: 'title', label: '제목', placeholder: '프로그램 제목' },
        ]}
        rowKey={({ id }) => id}
        columns={[
          {
            key: 'title',
            header: '프로그램',
            render: ({ id, title, coverImageUrl }) => (
              <span className="flex items-center gap-2.5">
                <Photo src={coverImageUrl} alt="대표 사진" lazy className="size-9 shrink-0 rounded-admin-control" />
                <TruncatedText text={title} href={programPath(id)} />
              </span>
            ),
          },
          { key: 'type', header: '유형', render: ({ type }) => (type ? PROGRAM_LABELS.type[type] : '-') },
          {
            key: 'status',
            header: '상태',
            render: ({ status, categoryHidden }) => (
              <span className="flex flex-col items-start">
                <StatusBadge tone={PROGRAM_TONES[status]} label={STATUS_LABELS.program[status]} />
                {categoryHidden && <span className="text-admin-caption text-text-muted">카테고리 숨김</span>}
              </span>
            ),
          },
          {
            key: 'schedules',
            header: '예약 가능한 일정',
            align: 'right',
            render: ({ status, upcomingScheduleCount }) =>
              status === 'PUBLIC' && upcomingScheduleCount === 0 ? (
                <span className="text-admin-caption text-warning">예약 가능한 일정 없음</span>
              ) : (
                `${upcomingScheduleCount.toLocaleString('ko-KR')}개`
              ),
          },
          {
            key: 'pendingBookings',
            header: '처리 대기',
            align: 'right',
            render: ({ pendingBookingCount }) => `${pendingBookingCount.toLocaleString('ko-KR')}건`,
          },
          {
            key: 'price',
            header: '1인당 가격',
            align: 'right',
            render: ({ price }) => (price === null ? '-' : formatPrice(price)),
          },
          {
            key: 'confirmMode',
            header: '확정 방식',
            render: ({ confirmMode }) => (confirmMode ? PROGRAM_LABELS.confirmMode[confirmMode] : '-'),
          },
          { key: 'updatedAt', header: '수정일', render: ({ updatedAt }) => formatAdminDateTime(updatedAt).split(' ')[0] },
          {
            key: 'actions',
            header: '관리',
            render: (program) => (
              <span className="flex gap-1.5">
                <Button disabled={suspended || pending !== null} onClick={() => void copy(program)}>
                  복제
                </Button>
                <Button disabled={pending !== null} onClick={() => setDeleting(program)}>
                  삭제
                </Button>
              </span>
            ),
          },
        ]}
        empty={
          isInitialFilters(control.params, SPEC) ? (
            <EmptyState message="아직 등록한 프로그램이 없어요." action={<NewProgramLink />} />
          ) : (
            <EmptyState message="조건에 맞는 프로그램이 없어요." />
          )
        }
      />
      <ConfirmDialog
        open={deleting !== null}
        title="프로그램을 삭제할까요?"
        confirmLabel="프로그램 삭제"
        pending={pending === 'delete'}
        onConfirm={() => deleting && void remove(deleting)}
        onClose={() => setDeleting(null)}
      >
        <p className="font-bold wrap-anywhere text-text">{deleting?.title}</p>
        <p>삭제하면 되돌릴 수 없어요.</p>
      </ConfirmDialog>
    </>
  );
}
