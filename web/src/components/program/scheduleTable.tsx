import { formatAdminDateTime, STATUS_LABELS } from '@gachibook/shared';

import { SCHEDULE_TONES } from '@/components/display/programStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import type { Column } from '@/components/list/DataTable';
import { scheduleStatus, type ScheduleDetail } from '@/lib/host/programs';

/** 일정 목록의 탭 (006 H-05, 011 A-11) */
export const SCHEDULE_TABS = { UPCOMING: '예정', PAST: '지난', CANCELLED: '취소' };
export type ScheduleTab = keyof typeof SCHEDULE_TABS;

/** 탭마다의 순서 이름. 정렬은 서버가 정한다 (006 research R5) */
export const SCHEDULE_SORT_LABELS: Record<ScheduleTab, string> = {
  UPCOMING: '첫 회차 가까운 순',
  PAST: '마지막 회차 최신순',
  CANCELLED: '취소일 최신순',
};

export const people = (count: number) => `${count.toLocaleString('ko-KR')}명`;

export const firstStart = ({ sessions }: ScheduleDetail) => formatAdminDateTime(sessions[0].startAt);

/** 일정의 정원, 신청, 상태 열 */
export const SCHEDULE_COLUMNS: Column<ScheduleDetail>[] = [
  { key: 'capacity', header: '정원', align: 'right', render: ({ capacity }) => people(capacity) },
  { key: 'taken', header: '자리 차지', align: 'right', render: ({ takenSeats }) => people(takenSeats) },
  {
    key: 'remaining',
    header: '잔여',
    align: 'right',
    render: ({ remainingSeats }) => `${remainingSeats.toLocaleString('ko-KR')}석`,
  },
  {
    key: 'pendingBookings',
    header: '처리 대기',
    align: 'right',
    render: ({ pendingBookingCount }) => `${pendingBookingCount.toLocaleString('ko-KR')}건`,
  },
  {
    key: 'status',
    header: '상태',
    render: (row) => {
      const status = scheduleStatus(row);
      return <StatusBadge tone={SCHEDULE_TONES[status]} label={STATUS_LABELS.schedule[status]} />;
    },
  },
];
