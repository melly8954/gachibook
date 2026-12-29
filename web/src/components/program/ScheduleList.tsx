'use client';

import type { components } from '@gachibook/api-types';
import { formatDateTime, groupSchedulesByMonth, sessionSummary, STATUS_LABELS } from '@gachibook/shared';
import { Check } from 'lucide-react';
import { useId, useState } from 'react';

import { Button } from '@/components/ui/Button';

export type UpcomingSchedule = components['schemas']['UpcomingSchedule'];

const FIRST_COUNT = 5;

type ScheduleListProps = {
  /** 첫 회차 시작 전인 일정. 가까운 순 */
  schedules: UpcomingSchedule[];
  selectedId: number | null;
  onSelect: (id: number) => void;
};

/**
 * C-03의 일정 목록과 고르기. 마감된 일정은 보이되 고를 수 없다 (007 C-03)
 *
 * 두 달 이상에 걸치면 월 버튼으로 한 달씩 보인다. 넓은 화면은 높이가 정해진 칸 안에서 스크롤하고, 휴대폰 폭은 5개를 넘으면 "더 보기"로 펼친다.
 */
export function ScheduleList(props: ScheduleListProps) {
  if (props.schedules.length === 0) {
    return <p className="text-text-muted">지금 신청할 수 있는 일정이 없어요</p>;
  }
  return (
    <fieldset className="flex min-w-0 flex-col gap-2">
      <legend className="sr-only">일정 선택</legend>
      <MonthList {...props} />
    </fieldset>
  );
}

function MonthList({ schedules, selectedId, onSelect }: ScheduleListProps) {
  const months = groupSchedulesByMonth(schedules);
  const [chosen, setChosen] = useState<string | null>(null);
  const month = months.find(({ key }) => key === chosen) ?? months[0];
  return (
    <>
      {months.length > 1 && (
        <div role="group" aria-label="달" className="-mx-1 flex gap-2 overflow-x-auto p-1">
          {months.map(({ key, name, schedules: inMonth }) => (
            <button
              key={key}
              type="button"
              aria-pressed={key === month.key}
              onClick={() => setChosen(key)}
              className="flex h-10 shrink-0 items-center gap-1 rounded-pill border border-divider px-4 text-label aria-pressed:border-primary-fill aria-pressed:bg-selected aria-pressed:text-selected-text"
            >
              {/* 다른 달을 보는 동안에도 고른 일정이 어느 달인지 알게 함 */}
              {inMonth.some(({ id }) => id === selectedId) && <Check aria-label="고른 일정이 있는 달" className="size-4" />}
              {name}
              <span className="font-normal tabular-nums">{inMonth.length}</span>
            </button>
          ))}
        </div>
      )}
      <Rows
        key={month.key}
        schedules={month.schedules}
        selectedId={selectedId}
        onSelect={onSelect}
        keepHeight={months.length > 1}
      />
    </>
  );
}

type RowsProps = ScheduleListProps & {
  /** 달을 바꿔도 아래 내용이 오르내리지 않게 칸의 높이를 고정한다 */
  keepHeight: boolean;
};

function Rows({ schedules, selectedId, onSelect, keepHeight }: RowsProps) {
  const name = useId();
  const [isExpanded, setIsExpanded] = useState(false);
  return (
    <>
      {/* 246px은 마지막 줄이 일부만 보여 더 있음을 알 수 있는 높이 (ui-design 8장) */}
      <div
        className={`flex flex-col gap-1.5 ${keepHeight ? 'md:h-[246px]' : 'md:max-h-[246px]'} md:overflow-y-auto md:rounded-control md:border md:border-divider md:bg-surface md:p-2`}
      >
        {schedules.map(({ id, sessions, status, remainingSeats }, index) => {
          const isOpen = status === 'OPEN';
          const summary = sessionSummary(sessions);
          const isFolded = !isExpanded && index >= FIRST_COUNT;
          return (
            <label
              key={id}
              className={`relative flex min-h-12 shrink-0 items-center justify-between gap-3 rounded-control border px-4 py-2.5 has-focus-visible:outline-2 has-focus-visible:-outline-offset-2 has-focus-visible:outline-primary ${isOpen ? 'cursor-pointer border-input-border bg-background md:border-divider has-checked:border-primary-fill has-checked:bg-selected has-checked:text-selected-text' : 'border-transparent bg-surface text-text-muted'} ${isFolded ? 'max-md:hidden' : ''}`}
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
              <span className="min-w-0">
                <span className="font-bold">{formatDateTime(sessions[0])}</span>
                {summary && <span className="block text-caption">{summary}</span>}
              </span>
              <span className="shrink-0 text-caption">
                {isOpen ? `${remainingSeats}자리 남음` : STATUS_LABELS.scheduleBadge[status]}
              </span>
            </label>
          );
        })}
      </div>
      {!isExpanded && schedules.length > FIRST_COUNT && (
        <div className="flex flex-col md:hidden">
          <Button variant="text" onClick={() => setIsExpanded(true)}>
            더 보기
          </Button>
        </div>
      )}
    </>
  );
}
