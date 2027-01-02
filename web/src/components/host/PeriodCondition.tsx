'use client';

import { useEffect, useRef, useState } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { Select } from '@/components/form/Select';
import type { AppliedCondition } from '@/components/list/AppliedConditions';
import { ConditionChip, ConditionRow } from '@/components/list/ConditionTable';
import { DATE_BASIS_LABELS } from '@/lib/host/bookings';
import { findPeriod, PERIOD_LABELS, periodRange, type Period } from '@/lib/host/period';
import { toOptions } from '@/lib/list/toOptions';
import type { ListParamsControl } from '@/lib/list/useListParams';

const PERIODS = Object.entries(PERIOD_LABELS) as [Period, string][];
const NO_PERIOD = { from: '', to: '' };

/** 예약 목록의 기간 조건. 기준과 함께 자주 쓰는 기간이나 날짜 두 개를 고른다 (008 H-07) */
export function PeriodCondition({ control }: { control: ListParamsControl }) {
  const { dateBasis, from = '', to = '' } = control.params.filters;
  const hasPeriod = from !== '' || to !== '';
  const period = findPeriod(from, to);
  // 날짜를 아직 넣지 않아 주소에 남지 않는 "직접 지정"
  const [isCustom, setCustom] = useState(false);
  const [hadPeriod, setHadPeriod] = useState(hasPeriod);
  if (hadPeriod !== hasPeriod) {
    setHadPeriod(hasPeriod);
    if (!hasPeriod) {
      setCustom(false);
    }
  }
  const custom = isCustom || (hasPeriod && period === null);
  const choose = (range: typeof NO_PERIOD) => {
    setCustom(false);
    control.setFilters(range);
  };
  return (
    <ConditionRow label="기간">
      <span className="w-36">
        <Select
          aria-label="기간 기준"
          value={dateBasis}
          onChange={(event) => control.setFilters({ dateBasis: event.target.value })}
        >
          {toOptions(DATE_BASIS_LABELS).map(({ value, label }) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </Select>
      </span>
      <ConditionChip selected={!custom && !hasPeriod} onSelect={() => choose(NO_PERIOD)}>
        전체
      </ConditionChip>
      {PERIODS.map(([value, label]) => (
        <ConditionChip key={value} selected={!custom && period === value} onSelect={() => choose(periodRange(value))}>
          {label}
        </ConditionChip>
      ))}
      <ConditionChip selected={custom} onSelect={() => setCustom(true)}>
        직접 지정
      </ConditionChip>
      {custom && (
        <span className="flex items-center gap-2">
          <DateInput label="시작일" value={from} max={to} onChange={(value) => control.setFilters({ from: value })} />
          ~
          <DateInput label="종료일" value={to} min={from} onChange={(value) => control.setFilters({ to: value })} />
        </span>
      )}
    </ConditionRow>
  );
}

type DateInputProps = { label: string; value: string; min?: string; max?: string; onChange: (value: string) => void };

function DateInput({ label, value, min, max, onChange }: DateInputProps) {
  const input = useRef<HTMLInputElement>(null);
  // 연도를 적는 도중의 빈 값이 적던 글을 지우지 않게 값으로 묶지 않고, 밖에서 바뀐 때만 맞춤
  useEffect(() => {
    if (input.current && input.current.value !== value) {
      input.current.value = value;
    }
  }, [value]);
  const apply = (next: string) => next !== value && onChange(next);
  return (
    <input
      ref={input}
      type="date"
      aria-label={label}
      defaultValue={value}
      min={min || undefined}
      max={max || undefined}
      // 연도를 다 적기 전에는 0002년 같은 값이 옴
      onChange={(event) => event.target.value >= '1000' && apply(event.target.value)}
      onBlur={(event) => apply(event.target.value)}
      className={`${controlClass(true)} w-40`}
    />
  );
}

/** 적용 중인 기간. 두 날짜를 함께 해제한다 */
export function periodConditions(control: ListParamsControl): AppliedCondition[] {
  const { dateBasis, from = '', to = '' } = control.params.filters;
  if (!from && !to) {
    return [];
  }
  const period = findPeriod(from, to);
  const basis = DATE_BASIS_LABELS[dateBasis as keyof typeof DATE_BASIS_LABELS] ?? '기간';
  const range = period ? PERIOD_LABELS[period] : `${from} ~ ${to}`.trim();
  return [{ label: `${basis}: ${range}`, onRemove: () => control.setFilters(NO_PERIOD) }];
}
