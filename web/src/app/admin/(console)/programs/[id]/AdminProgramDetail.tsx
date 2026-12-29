'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime, formatDuration, formatPrice, PROGRAM_LABELS, STATUS_LABELS } from '@gachibook/shared';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { CircleAlert } from 'lucide-react';
import Link from 'next/link';
import { Suspense, useState } from 'react';

import { Facts, LongText, Panel } from '@/components/admin/Panel';
import { DeletedProgramBadge } from '@/components/booking/BookingBadge';
import { Photo } from '@/components/display/Photo';
import { PROGRAM_TONES } from '@/components/display/programStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { ReasonDialog } from '@/components/feedback/ReasonDialog';
import { PageHeader } from '@/components/layout/PageHeader';
import { EmptyState } from '@/components/list/EmptyState';
import { PagedList, type PagedResult } from '@/components/list/PagedList';
import { QueryView } from '@/components/list/QueryView';
import { Tabs } from '@/components/list/Tabs';
import {
  firstStart,
  people,
  SCHEDULE_COLUMNS,
  SCHEDULE_SORT_LABELS,
  SCHEDULE_TABS,
  type ScheduleTab,
} from '@/components/program/scheduleTable';
import { Button } from '@/components/ui/Button';
import { ADMIN_PROGRAMS_API, ADMIN_PROGRAMS_PATH, adminHostPath } from '@/lib/admin/operations';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';
import { guestLabel } from '@/lib/host/bookings';
import { GUEST_VISIBILITY_LABELS, type ScheduleDetail } from '@/lib/host/programs';
import type { ListSpec } from '@/lib/list/listParams';
import { useListParams } from '@/lib/list/useListParams';

type Program = components['schemas']['AdminProgramDetail'];

const EMPTY: Record<ScheduleTab, string> = {
  UPCOMING: '예정된 일정이 없습니다.',
  PAST: '지난 일정이 없습니다.',
  CANCELLED: '취소한 일정이 없습니다.',
};
const SCHEDULES_SPEC: ListSpec = { filters: ['tab'], sorts: [{ value: '', label: '' }] };

export function AdminProgramDetail({ id }: { id: string }) {
  const api = `${ADMIN_PROGRAMS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<Program>(api) });
  return <QueryView query={query}>{(program) => <Content api={api} program={program} />}</QueryView>;
}

function Content({ api, program }: { api: string; program: Program }) {
  const { availableActions, deletedAt, operatorHiddenReason, status, title } = program;
  const [hiding, setHiding] = useState(false);
  const [hiddenCount, setHiddenCount] = useState(0);
  const { run, pending } = useProcess<'hide' | 'release'>({
    reload: [api],
    statusLabels: { ...STATUS_LABELS.program, ...STATUS_LABELS.deletedProgram },
  });
  const hide = async (reason: string) => {
    if (await run('hide', `${api}/hiding`, '프로그램을 비공개했습니다.', { json: { reason } })) {
      setHiddenCount((count) => count + 1);
    }
    // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
    setHiding(false);
  };

  return (
    <>
      <PageHeader
        title={title}
        crumb="백오피스"
        back={{ href: ADMIN_PROGRAMS_PATH, label: '프로그램' }}
        actions={
          <>
            {availableActions.includes('HIDE') && (
              <Button disabled={pending !== null} onClick={() => setHiding(true)}>
                운영자 비공개
              </Button>
            )}
            {availableActions.includes('RELEASE') && (
              <Button
                variant="primary"
                disabled={pending !== null}
                loading={pending === 'release'}
                onClick={() =>
                  void run(
                    'release',
                    `${api}/hiding-release`,
                    '비공개를 해제했습니다. 호스트가 다시 공개해야 손님에게 보입니다.',
                  )
                }
              >
                비공개 해제
              </Button>
            )}
          </>
        }
      />
      <div className="flex flex-col gap-5">
        {operatorHiddenReason && (
          <section
            aria-label="운영자 비공개 안내"
            className="flex items-start gap-3 rounded-admin-card border border-error bg-card px-4 py-3"
          >
            <CircleAlert aria-hidden className="size-5 shrink-0 text-error" />
            <div>
              <p className="font-bold">운영자가 비공개한 프로그램입니다.</p>
              <p>
                <LongText>{`사유: ${operatorHiddenReason}`}</LongText>
              </p>
            </div>
          </section>
        )}
        <Panel title="프로그램 정보">
          <Facts
            items={[
              [
                '상태',
                <span key="status" className="flex flex-wrap items-center gap-2">
                  <StatusBadge tone={PROGRAM_TONES[status]} label={STATUS_LABELS.program[status]} />
                  {deletedAt && <DeletedProgramBadge />}
                </span>,
              ],
              ...programFacts(program),
            ]}
          />
        </Panel>
        <section aria-labelledby="program-schedules">
          <h2 id="program-schedules" className="mb-2 text-admin-title">
            일정
          </h2>
          <Suspense>
            <Schedules api={`${api}/schedules`} isCourse={program.type === 'COURSE'} />
          </Suspense>
        </section>
      </div>
      <ReasonDialog
        // 비공개했으면 쓰던 사유를 비움
        key={hiddenCount}
        open={hiding}
        title="운영자 비공개"
        reasonLabel="비공개 사유"
        confirmLabel="운영자 비공개"
        pending={pending === 'hide'}
        onConfirm={(reason) => void hide(reason)}
        onClose={() => setHiding(false)}
      >
        <p className="font-bold text-text">
          <LongText>{title}</LongText>
        </p>
        <p>
          손님 화면에서 사라지고 새 신청을 받지 않습니다. 이미 들어온 예약은 호스트가 계속 처리합니다. 사유는
          호스트에게 보입니다.
        </p>
      </ReasonDialog>
    </>
  );
}

const longText = (text: string | null) => (text ? <LongText>{text}</LongText> : '-');

/** 작성 중이면 비어 있는 항목이 있다 (006 FR-002) */
function programFacts(program: Program): [string, React.ReactNode][] {
  const { bookingCloseHours, category, confirmMode, deletedAt, durationMinutes, hostActivityName, images, level } = program;
  const { maxPartySize, price, type } = program;
  const address = [program.roadAddress, program.detailAddress].filter(Boolean).join(' ');
  return [
    [
      '손님 화면',
      program.guestVisibility ? GUEST_VISIBILITY_LABELS[program.guestVisibility] : '손님에게 안 보임',
    ],
    [
      '호스트',
      hostActivityName ? (
        <Link key="host" href={adminHostPath(program.hostMemberId)} className="wrap-anywhere text-primary">
          {hostActivityName}
        </Link>
      ) : (
        guestLabel(null)
      ),
    ],
    ['카테고리', category ? category.name + (category.hidden ? ' (숨김)' : '') : '-'],
    ['유형', type ? PROGRAM_LABELS.type[type] : '-'],
    ['난이도', level ? PROGRAM_LABELS.level[level] : '-'],
    ['소개', longText(program.intro)],
    [
      '사진',
      images.length === 0 ? (
        '-'
      ) : (
        <span key="images" className="flex flex-wrap gap-2">
          {images.map(({ imageId, url }, index) => (
            <Photo
              key={imageId}
              src={url}
              alt={index === 0 ? '대표 사진' : `사진 ${index + 1}`}
              lazy
              className="size-24 rounded-admin-control"
            />
          ))}
        </span>
      ),
    ],
    ['주소', longText(address)],
    ['1인당 가격', price === null ? '-' : formatPrice(price)],
    ['1회 최대 인원', maxPartySize === null ? '-' : people(maxPartySize)],
    ['예약 마감', bookingCloseHours === null ? '-' : `첫 회차 시작 ${bookingCloseHours}시간 전`],
    ['확정 방식', confirmMode ? PROGRAM_LABELS.confirmMode[confirmMode] : '-'],
    ['소요 시간', durationMinutes === null ? '-' : formatDuration(durationMinutes)],
    ['포함 사항', longText(program.inclusions)],
    ['준비물', longText(program.materials)],
    ['등록일', formatAdminDateTime(program.createdAt).split(' ')[0]],
    ...(deletedAt ? [['삭제 시각', formatAdminDateTime(deletedAt)] as [string, string]] : []),
  ];
}

/** 읽기 전용 일정 목록. 탭은 H-05와 같다 (011 contracts/screens.md 3장) */
function Schedules({ api, isCourse }: { api: string; isCourse: boolean }) {
  const control = useListParams(SCHEDULES_SPEC);
  const { page, size, filters } = control.params;
  const tab = filters.tab in SCHEDULE_TABS ? (filters.tab as ScheduleTab) : 'UPCOMING';
  const search = new URLSearchParams({ tab, page: String(page), size: String(size) }).toString();
  const query = useQuery({
    queryKey: [api, search],
    queryFn: () => apiFetch<PagedResult<ScheduleDetail>>(`${api}?${search}`),
    // 탭을 바꿨을 때 다른 탭의 일정을 보이지 않음
    placeholderData: (previous, previousQuery) =>
      String(previousQuery?.queryKey[1]).startsWith(`tab=${tab}&`) ? keepPreviousData(previous) : undefined,
  });
  return (
    <>
      <Tabs
        label="일정 상태"
        tabs={SCHEDULE_TABS}
        current={tab}
        onChange={(next) => control.setFilters({ tab: next === 'UPCOMING' ? '' : next })}
      />
      <PagedList
        caption={`${SCHEDULE_TABS[tab]} 일정`}
        control={{ ...control, spec: { ...SCHEDULES_SPEC, sorts: [{ value: '', label: SCHEDULE_SORT_LABELS[tab] }] } }}
        query={query}
        filters={[]}
        rowKey={({ id }) => id}
        columns={[
          { key: 'start', header: isCourse ? '첫 회차 일시' : '회차 일시', render: firstStart },
          ...(isCourse
            ? [{ key: 'sessions', header: '회차', render: ({ sessions }: ScheduleDetail) => `${sessions.length}회차` }]
            : []),
          ...SCHEDULE_COLUMNS,
          ...(tab === 'CANCELLED'
            ? [{ key: 'reason', header: '취소 사유', text: ({ cancelReason }: ScheduleDetail) => cancelReason ?? '-' }]
            : []),
        ]}
        empty={<EmptyState message={EMPTY[tab]} />}
      />
    </>
  );
}
