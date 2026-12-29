'use client';

import type { components } from '@gachibook/api-types';
import {
  type ApiClientError,
  formatAdminDateTime,
  formatPrice,
  formatPriceRange,
  PROGRAM_LABELS,
  STATUS_LABELS,
} from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { Suspense, useState } from 'react';

import { Photo } from '@/components/display/Photo';
import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice } from '@/components/feedback/ConflictNotice';
import { useMyHost } from '@/components/host/HostCenter';
import { PageHeader } from '@/components/layout/PageHeader';
import { ChipCondition, chipConditions, ConditionTable, SearchCondition } from '@/components/list/ConditionTable';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { RowMenu } from '@/components/list/RowMenu';
import { TruncatedText } from '@/components/list/TruncatedText';
import { Switch } from '@/components/form/Switch';
import { ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { pendingBookingsPath } from '@/lib/host/bookings';
import {
  programApi,
  programPath,
  PROGRAMS_API,
  PROGRAMS_PATH,
  schedulesPath,
  type ProgramDetail,
} from '@/lib/host/programs';
import { isInitialFilters, toApiQuery, type ListSpec } from '@/lib/list/listParams';
import { toOptions } from '@/lib/list/toOptions';
import { useListParams } from '@/lib/list/useListParams';

type ProgramSummary = components['schemas']['ProgramSummary'];

const SPEC: ListSpec = {
  filters: ['type', 'status', 'priceRangeId', 'confirmMode', 'title'],
  multiple: ['type', 'status', 'priceRangeId', 'confirmMode'],
  sorts: [
    { value: 'updatedAt,desc', label: '수정일 최신순' },
    { value: 'title,asc', label: '제목 가나다순' },
    { value: 'price,asc', label: '가격 낮은순' },
    { value: 'price,desc', label: '가격 높은순' },
    { value: 'pendingBookingCount,desc', label: '처리 대기 많은순' },
  ],
};
const PRICE_RANGES_API = '/api/price-ranges';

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

// 006 H-03: 작성 중은 채울 항목이 있을 수 있어 상세에서 공개하고, 운영자 비공개는 호스트가 바꿀 수 없음
const isSwitchable = ({ status }: ProgramSummary) => status === 'PUBLIC' || status === 'PRIVATE';

/** 공개 여부를 바꾸면 손님에게 어떻게 보이는지 */
function visibilityResult({ status, categoryHidden, upcomingScheduleCount }: ProgramSummary): string {
  if (status === 'PUBLIC') {
    return '손님 화면에서 보이지 않게 돼요. 언제든 다시 공개할 수 있어요.';
  }
  if (categoryHidden) {
    return '카테고리가 숨겨져 있어, 공개해도 손님에게 보이지 않아요.';
  }
  return upcomingScheduleCount === 0
    ? '예약 가능한 일정이 없어요. 일정을 등록해야 손님이 목록과 검색에서 볼 수 있어요.'
    : '손님 화면에 바로 보여요.';
}

/** H-03 프로그램 목록 (006 FR-005, FR-010, FR-011) */
export default function Page() {
  return (
    <>
      <PageHeader title="프로그램 관리" crumb="호스트 센터" actions={<NewProgramLink />} />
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
  const search = toApiQuery(control.params, SPEC);
  const query = useQuery({
    queryKey: [PROGRAMS_API, search],
    queryFn: () => apiFetch<PagedResult<ProgramSummary>>(`${PROGRAMS_API}?${search}`),
    placeholderData: keepPreviousData,
  });
  const priceRanges = useQuery({
    queryKey: [PRICE_RANGES_API],
    queryFn: () => apiFetch<components['schemas']['PublicPriceRangeList']>(PRICE_RANGES_API),
  });
  const chips = [
    { name: 'type', label: '유형', options: toOptions(PROGRAM_LABELS.type) },
    { name: 'status', label: '상태', options: toOptions(STATUS_LABELS.program) },
    {
      name: 'priceRangeId',
      label: '1인당 가격대',
      options: (priceRanges.data?.items ?? []).map(({ id, lowerBound, upperBound }) => ({
        value: String(id),
        label: formatPriceRange(lowerBound, upperBound),
      })),
    },
    { name: 'confirmMode', label: '확정 방식', options: toOptions(PROGRAM_LABELS.confirmMode) },
  ];
  const { title } = control.params.filters;
  const [deleting, setDeleting] = useState<ProgramSummary | null>(null);
  const [switching, setSwitching] = useState<ProgramSummary | null>(null);
  const { run, pending, conflict, reloadLatest } = useProcess<'copy' | 'delete' | 'visibility'>({
    reload: [PROGRAMS_API],
    statusLabels: STATUS_LABELS.program,
    staleCodes: ['PROGRAM_OPERATOR_HIDDEN'],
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

  const switchVisibility = async ({ id, version, status }: ProgramSummary) => {
    if (status === 'PUBLIC') {
      await run('visibility', `${programApi(id)}/unpublication`, '프로그램을 비공개로 바꿨어요.');
    } else {
      await run('visibility', `${programApi(id)}/publication`, '프로그램을 공개했어요.', { json: { version } });
    }
    setSwitching(null);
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
        panel={{
          table: (
            <ConditionTable>
              {chips.map((chip) => (
                <ChipCondition key={chip.name} control={control} {...chip} />
              ))}
              <SearchCondition control={control} name="title" label="제목" placeholder="프로그램 제목" />
            </ConditionTable>
          ),
          conditions: [
            ...chips.flatMap((chip) => chipConditions(control, chip)),
            ...(title ? [{ label: `제목: ${title}`, onRemove: () => control.setFilters({ title: '' }) }] : []),
          ],
        }}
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
            key: 'visibility',
            header: '손님에게 공개',
            render: (program) => (
              <span className="flex items-center gap-2">
                <Switch
                  checked={program.status === 'PUBLIC'}
                  label={`${program.title} 공개`}
                  disabled={!isSwitchable(program) || pending !== null || (suspended && program.status !== 'PUBLIC')}
                  onChange={() => setSwitching(program)}
                />
                {!isSwitchable(program) && (
                  <span className="text-text-muted">{STATUS_LABELS.program[program.status]}</span>
                )}
                {program.categoryHidden && <span className="text-text-muted">카테고리 숨김</span>}
              </span>
            ),
          },
          { key: 'todo', header: '확인할 일', render: (program) => <Todos program={program} /> },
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
            header: '더 보기',
            pinned: true,
            render: (program) => (
              <RowMenu
                label={`${program.title} 더 보기`}
                items={[
                  { label: '일정 관리', onSelect: () => router.push(schedulesPath(program.id)) },
                  { label: '수정', onSelect: () => router.push(programPath(program.id)) },
                  // 006 FR-011: 운영자가 비공개한 프로그램은 복제할 수 없음
                  ...(program.status === 'OPERATOR_HIDDEN'
                    ? []
                    : [{ label: '복제', disabled: suspended || pending !== null, onSelect: () => void copy(program) }]),
                  { label: '삭제', disabled: pending !== null, onSelect: () => setDeleting(program) },
                ]}
              />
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
        open={switching !== null}
        title={switching?.status === 'PUBLIC' ? '프로그램을 비공개로 바꿀까요?' : '프로그램을 공개할까요?'}
        confirmLabel={switching?.status === 'PUBLIC' ? '비공개로 바꾸기' : '공개하기'}
        confirmVariant="primary"
        pending={pending === 'visibility'}
        onConfirm={() => switching && void switchVisibility(switching)}
        onClose={() => setSwitching(null)}
      >
        <p className="font-bold wrap-anywhere text-text">{switching?.title}</p>
        <p>{switching && visibilityResult(switching)}</p>
      </ConfirmDialog>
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

/** 할 일이 있는 행에만 보이는, 그 일을 하는 화면의 링크 (006 H-03) */
function Todos({ program: { id, status, pendingBookingCount, upcomingScheduleCount } }: { program: ProgramSummary }) {
  return (
    <span className="flex items-center gap-3 font-bold text-warning">
      {pendingBookingCount > 0 && (
        <Link href={pendingBookingsPath(id)} className="underline">
          {`신청 ${pendingBookingCount.toLocaleString('ko-KR')}건 처리하기`}
        </Link>
      )}
      {status === 'PUBLIC' && upcomingScheduleCount === 0 && (
        <Link href={schedulesPath(id)} className="underline">
          예약 가능한 일정 없음
        </Link>
      )}
      {status === 'OPERATOR_HIDDEN' && (
        <Link href={programPath(id)} className="underline">
          비공개 사유 보기
        </Link>
      )}
    </span>
  );
}
