'use client';

import { type ApiClientError, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useParams } from 'next/navigation';
import { Suspense, useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice } from '@/components/feedback/ConflictNotice';
import { ReasonDialog } from '@/components/feedback/ReasonDialog';
import { LeaveScope } from '@/components/form/LeaveScope';
import { useMyHost } from '@/components/host/HostCenter';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { QueryView } from '@/components/list/QueryView';
import { Tabs } from '@/components/list/Tabs';
import { CapacityDialog } from '@/components/program/CapacityDialog';
import { canAddSchedule, IncompleteProgram } from '@/components/program/IncompleteProgram';
import {
  firstStart,
  people,
  SCHEDULE_COLUMNS,
  SCHEDULE_SORT_LABELS,
  SCHEDULE_TABS,
  type ScheduleTab,
} from '@/components/program/scheduleTable';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { PENDING_BOOKINGS_API, scheduleBookingsPath } from '@/lib/host/bookings';
import {
  programApi,
  programPath,
  PROGRAMS_PATH,
  schedulesApi,
  schedulesPath,
  type ProgramDetail,
  type ScheduleDetail,
} from '@/lib/host/programs';
import type { ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

import { AnnouncementDialog } from './AnnouncementDialog';

const EMPTY: Record<ScheduleTab, string> = {
  UPCOMING: '예정된 일정이 없어요.',
  PAST: '지난 일정이 없어요.',
  CANCELLED: '취소한 일정이 없어요.',
};
const SPEC: ListSpec = { filters: ['tab'], sorts: [{ value: '', label: '' }] };

/** H-05 일정 목록 (006 FR-006, FR-007) */
export default function Page() {
  const { id } = useParams<{ id: string }>();
  const api = programApi(id);
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<ProgramDetail>(api) });
  return (
    <QueryView query={query} fresh>
      {(program) => (
        <>
          <PageHeader
            title="일정"
            back={[
              { href: PROGRAMS_PATH, label: '프로그램 관리' },
              { href: programPath(program.id), label: program.title },
            ]}
            actions={<NewScheduleLink program={program} />}
          />
          <Suspense>
            <LeaveScope>
              <ScheduleList program={program} />
            </LeaveScope>
          </Suspense>
        </>
      )}
    </QueryView>
  );
}

// 005 FR-003: 정지 중에는 일정을 더할 수 없음
const useSuspended = () => Boolean(useMyHost()?.suspension);

function NewScheduleLink({ program }: { program: ProgramDetail }) {
  const suspended = useSuspended();
  return canAddSchedule(program) ? (
    <ButtonLink href={`${schedulesPath(program.id)}/new`} variant="primary" disabled={suspended}>
      일정 등록
    </ButtonLink>
  ) : null;
}

/** 정원이 자리를 차지한 인원보다 작다는 안내는 정원 칸의 오류로 온다 (008 contracts/integration.md 2장) */
const capacityMessage = ({ fieldErrors }: ApiClientError) =>
  fieldErrors?.find(({ field }) => field === 'capacity')?.message ?? null;

type Action = 'capacity' | 'announce' | 'cancel' | 'delete';

function ScheduleList({ program }: { program: ProgramDetail }) {
  const suspended = useSuspended();
  const control = useListParams(SPEC);
  const { page, size, filters } = control.params;
  const tab = filters.tab in SCHEDULE_TABS ? (filters.tab as ScheduleTab) : 'UPCOMING';
  const api = schedulesApi(program.id);
  const search = new URLSearchParams({ tab, page: String(page), size: String(size) }).toString();
  const query = useQuery({
    queryKey: [api, search],
    queryFn: () => apiFetch<PagedResult<ScheduleDetail>>(`${api}?${search}`),
    // 탭을 바꿨을 때 다른 탭의 일정을 보이지 않음
    placeholderData: (previous, previousQuery) =>
      String(previousQuery?.queryKey[1]).startsWith(`tab=${tab}&`) ? keepPreviousData(previous) : undefined,
  });
  const [schedule, setSchedule] = useState<ScheduleDetail | null>(null);
  const [action, setAction] = useState<Action | null>(null);
  const { run, pending, conflict, reloadLatest } = useProcess<Action>({
    // 일정을 취소하면 처리 대기 신청도 함께 취소됨
    reload: [api, PENDING_BOOKINGS_API],
    statusLabels: STATUS_LABELS.schedule,
    staleCodes: ['SCHEDULE_ALREADY_STARTED'],
  });
  const busy = pending !== null;
  const act = (row: ScheduleDetail, next: Action) => () => {
    setSchedule(row);
    setAction(next);
  };
  // 창만 닫고 일정은 남겨, 실패한 뒤 다시 열면 쓰던 취소 사유가 있게 함
  const close = () => setAction(null);

  const process = async (path: string, done: string, request: Parameters<typeof run>[3]) => {
    if (action && schedule && (await run(action, `${api}/${schedule.id}${path}`, done, request))) {
      setSchedule(null);
    }
    close();
  };

  return (
    <>
      <Tabs
        label="일정 상태"
        tabs={SCHEDULE_TABS}
        current={tab}
        onChange={(next) => control.setFilters({ tab: next === 'UPCOMING' ? '' : next })}
      />
      {conflict && (
        <div className="mb-4">
          <ConflictNotice
            error={conflict}
            modified={{ title: '그사이 일정이 바뀌었어요.', body: '최신 내용을 확인한 뒤 다시 시도해 주세요.' }}
            loading={pending === 'reload'}
            onReload={() => void reloadLatest()}
          />
        </div>
      )}
      <PagedList
        caption={`${SCHEDULE_TABS[tab]} 일정`}
        control={{ ...control, spec: { ...SPEC, sorts: [{ value: '', label: SCHEDULE_SORT_LABELS[tab] }] } }}
        query={query}
        filters={[]}
        rowKey={({ id }) => id}
        columns={[
          {
            key: 'start',
            header: program.type === 'COURSE' ? '첫 회차 일시' : '회차 일시',
            text: firstStart,
            href: ({ id }) => scheduleBookingsPath(program.id, id),
          },
          ...(program.type === 'COURSE'
            ? [{ key: 'sessions', header: '회차', render: ({ sessions }: ScheduleDetail) => `${sessions.length}회차` }]
            : []),
          ...SCHEDULE_COLUMNS,
          {
            key: 'announcements',
            header: '보낸 안내',
            align: 'right',
            // 009 FR-007: 보낼 수 없게 된 일정도 지난 안내는 볼 수 있음
            render: (row) =>
              row.announcementCount === 0 ? (
                '0건'
              ) : (
                <button
                  type="button"
                  disabled={busy}
                  onClick={act(row, 'announce')}
                  className="font-bold text-primary underline underline-offset-2"
                >
                  {`${row.announcementCount.toLocaleString('ko-KR')}건`}
                </button>
              ),
          },
          {
            key: 'actions',
            header: '관리',
            render: (row) => {
              const changeable = row.status === 'UPCOMING' && !row.started;
              return (
                <span className="flex gap-1.5">
                  {/* 006 FR-006, FR-007: 첫 회차가 시작됐거나 취소된 일정은 고치거나 취소할 수 없음 */}
                  {changeable && (
                    <>
                      <ButtonLink href={`${schedulesPath(program.id)}/${row.id}`}>수정</ButtonLink>
                      <Button disabled={busy} onClick={act(row, 'capacity')}>
                        정원 변경
                      </Button>
                    </>
                  )}
                  {row.announceable && (
                    <Button disabled={busy} onClick={act(row, 'announce')}>
                      손님 안내
                    </Button>
                  )}
                  {changeable && (
                    <Button disabled={busy} onClick={act(row, 'cancel')}>
                      일정 취소
                    </Button>
                  )}
                  <ButtonLink href={`${schedulesPath(program.id)}/new?copyFrom=${row.id}`} disabled={suspended}>
                    복사
                  </ButtonLink>
                  {/* 006 FR-007: 예약을 받은 적이 있으면 삭제할 수 없음 */}
                  {row.deletable && (
                    <Button disabled={busy} onClick={act(row, 'delete')}>
                      삭제
                    </Button>
                  )}
                </span>
              );
            },
          },
        ]}
        empty={
          tab === 'UPCOMING' && !canAddSchedule(program) ? (
            <IncompleteProgram program={program} />
          ) : (
            <EmptyState
              message={EMPTY[tab]}
              action={tab === 'UPCOMING' ? <NewScheduleLink program={program} /> : undefined}
            />
          )
        }
      />
      {schedule && (
        <>
          <CapacityDialog
            key={`capacity-${schedule.id}-${schedule.version}`}
            open={action === 'capacity'}
            scheduleName={firstStart(schedule)}
            capacity={schedule.capacity}
            pending={pending === 'capacity'}
            onConfirm={(capacity) =>
              void process('/capacity', '정원을 바꿨어요.', {
                method: 'PUT',
                json: { capacity, version: schedule.version },
                toMessage: capacityMessage,
              })
            }
            onClose={close}
          />
          <AnnouncementDialog
            key={`announce-${schedule.id}`}
            open={action === 'announce'}
            api={api}
            scheduleId={schedule.id}
            scheduleName={firstStart(schedule)}
            announceable={schedule.announceable}
            onClose={close}
          />
          <ReasonDialog
            key={`cancel-${schedule.id}-${schedule.version}`}
            open={action === 'cancel'}
            title="일정을 취소할까요?"
            reasonLabel="취소 사유"
            confirmLabel="일정 취소"
            pending={pending === 'cancel'}
            onConfirm={(reason) =>
              void process('/cancellation', '일정을 취소했어요.', { json: { reason, version: schedule.version } })
            }
            onClose={close}
          >
            <p className="font-bold text-text">{firstStart(schedule)}</p>
            {schedule.hasActiveBooking && (
              <p className="font-bold text-text">
                {`이 일정의 예약(${people(schedule.takenSeats)})도 모두 함께 취소돼요.`}
              </p>
            )}
            <p>취소하면 되돌릴 수 없어요. 사유는 예약한 손님에게 그대로 보여요.</p>
          </ReasonDialog>
          <ConfirmDialog
            open={action === 'delete'}
            title="일정을 삭제할까요?"
            confirmLabel="일정 삭제"
            pending={pending === 'delete'}
            onConfirm={() =>
              void process(`?version=${schedule.version}`, '일정을 삭제했어요.', { method: 'DELETE' })
            }
            onClose={close}
          >
            <p className="font-bold text-text">{firstStart(schedule)}</p>
            <p>삭제하면 되돌릴 수 없어요.</p>
          </ConfirmDialog>
        </>
      )}
    </>
  );
}
