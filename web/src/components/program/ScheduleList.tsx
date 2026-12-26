'use client';

import type { components } from '@gachibook/api-types';
import { formatSessions, STATUS_LABELS } from '@gachibook/shared';
import { useId, useState } from 'react';

import { StatusBadge } from '@/components/display/StatusBadge';
import { Button } from '@/components/ui/Button';

export type UpcomingSchedule = components['schemas']['UpcomingSchedule'];

const FIRST_COUNT = 5;

type ScheduleListProps = {
  /** 첫 회차 시작 전인 일정. 가까운 순 */
  schedules: UpcomingSchedule[];
  selectedId: number | null;
  onSelect: (id: number) => void;
};

/** C-03의 일정 목록과 고르기. 마감된 일정은 보이되 고를 수 없다 (007 C-03) */
export function ScheduleList({ schedules, selectedId, onSelect }: ScheduleListProps) {
  const name = useId();
  const [isExpanded, setIsExpanded] = useState(false);
  if (schedules.length === 0) {
    return <p className="text-text-muted">지금 신청할 수 있는 일정이 없어요</p>;
  }
  const shown = isExpanded ? schedules : schedules.slice(0, FIRST_COUNT);
  return (
    <fieldset className="flex min-w-0 flex-col gap-2">
      <legend className="sr-only">일정 선택</legend>
      {shown.map(({ id, sessions, status, remainingSeats }) => {
        const isOpen = status === 'OPEN';
        return (
          <label
            key={id}
            className={`relative flex min-h-12 items-center justify-between gap-3 rounded-control border px-4 py-3 has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary ${isOpen ? 'cursor-pointer border-input-border has-checked:border-primary-fill has-checked:bg-selected has-checked:text-selected-text' : 'border-transparent bg-surface text-text-disabled'}`}
          >
            <input
              type="radio"
              name={name}
              value={id}
              checked={id === selectedId}
              disabled={!isOpen}
              onChange={() => onSelect(id)}
              className="sr-only"
            />
            <span className="min-w-0">{formatSessions(sessions)}</span>
            <span className="shrink-0">
              {isOpen ? (
                `${remainingSeats}자리 남음`
              ) : (
                <StatusBadge tone="gray" label={STATUS_LABELS.scheduleBadge[status]} />
              )}
            </span>
          </label>
        );
      })}
      {shown.length < schedules.length && (
        <Button variant="text" onClick={() => setIsExpanded(true)}>
          더 보기
        </Button>
      )}
    </fieldset>
  );
}
