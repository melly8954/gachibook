'use client';

import { Search } from 'lucide-react';
import { useEffect, useEffectEvent, useState } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { Select } from '@/components/form/Select';
import { filterValue } from '@/lib/list/listParams';
import type { ListParamsControl } from '@/lib/list/useListParams';

import type { AppliedCondition } from './AppliedConditions';
import { manageChipClass } from './FilterMenu';

const APPLY_DELAY_MS = 400;

type Option = { value: string; label: string };
type ConditionProps = { control: ListParamsControl; name: string; label: string };

/** 조건의 값을 모두 펼쳐 두고 고르는 즉시 적용하는 표 (001 FR-018, ui-design 8장 "펼친 조건 표") */
export function ConditionTable({ children }: { children: React.ReactNode }) {
  return (
    <div className="mb-5 divide-y divide-divider overflow-hidden rounded-admin-card border border-divider bg-card">
      {children}
    </div>
  );
}

/** 조건 한 줄. 왼쪽에 이름, 오른쪽에 고를 것을 둔다 */
export function ConditionRow({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div role="group" aria-label={label} className="flex">
      <p aria-hidden className="flex w-32 shrink-0 items-center bg-surface px-4 font-bold">
        {label}
      </p>
      <div className="flex min-h-12 min-w-0 flex-1 flex-wrap items-center gap-2 px-4 py-1.5">{children}</div>
    </div>
  );
}

type ConditionChipProps = { selected: boolean; onSelect: () => void; children: React.ReactNode };

export function ConditionChip({ selected, onSelect, children }: ConditionChipProps) {
  return (
    <button type="button" aria-pressed={selected} onClick={onSelect} className={manageChipClass(selected)}>
      {children}
    </button>
  );
}

const valuesOf = (control: ListParamsControl, name: string) =>
  filterValue(control.params, name, control.spec).split(',').filter(Boolean);

/** 값을 여러 개 고르는 조건. "전체"를 누르면 조건을 푼다 */
export function ChipCondition({ control, name, label, options }: ConditionProps & { options: Option[] }) {
  const values = valuesOf(control, name);
  const toggle = (value: string) => {
    const next = values.includes(value) ? values.filter((other) => other !== value) : [...values, value];
    // 고른 순서와 관계없이 같은 주소가 되게 항목의 순서로 적음
    const ordered = options.flatMap((option) => (next.includes(option.value) ? option.value : []));
    control.setFilters({ [name]: ordered.join() });
  };
  return (
    <ConditionRow label={label}>
      <ConditionChip selected={values.length === 0} onSelect={() => control.setFilters({ [name]: '' })}>
        전체
      </ConditionChip>
      {options.map((option) => (
        <ConditionChip
          key={option.value}
          selected={values.includes(option.value)}
          onSelect={() => toggle(option.value)}
        >
          {option.label}
        </ConditionChip>
      ))}
    </ConditionRow>
  );
}

type ConditionSelectProps = ConditionProps & {
  options: Option[];
  emptyLabel: string;
  disabled?: boolean;
  /** 이 값을 바꿀 때 함께 뺄 조건 */
  clears?: Record<string, string>;
};

/** 항목이 계속 늘어나 펼쳐 둘 수 없는 조건의 고르기 칸 */
export function ConditionSelect({ control, name, label, options, emptyLabel, disabled, clears }: ConditionSelectProps) {
  return (
    <span className="w-72">
      <Select
        aria-label={label}
        value={filterValue(control.params, name, control.spec)}
        disabled={disabled}
        onChange={(event) => control.setFilters({ [name]: event.target.value, ...clears })}
      >
        <option value="">{emptyLabel}</option>
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </Select>
    </span>
  );
}

/** 고른 값마다 하나씩 해제할 수 있는, 적용 중인 조건 */
export const chipConditions = (
  control: ListParamsControl,
  { name, label, options }: { name: string; label: string; options: Option[] },
): AppliedCondition[] => {
  const values = valuesOf(control, name);
  return values.map((value) => ({
    label: `${label}: ${options.find((option) => option.value === value)?.label ?? value}`,
    onRemove: () => control.setFilters({ [name]: values.filter((other) => other !== value).join() }),
  }));
};

/** 검색어. 입력을 멈추면 적용한다 */
export function SearchCondition({ control, name, label, placeholder }: ConditionProps & { placeholder: string }) {
  const applied = filterValue(control.params, name, control.spec);
  const [text, setText] = useState(applied);
  /** 마지막으로 적용한 검색어 */
  const [sent, setSent] = useState(applied);
  const [seen, setSeen] = useState(applied);
  if (seen !== applied) {
    setSeen(applied);
    // 조건을 해제하거나 뒤로 가서 바뀐 값만 칸에 채움. 자기가 적용한 값이면 그사이 더 적은 글을 지우지 않음
    if (applied !== sent) {
      setText(applied);
      setSent(applied);
    }
  }

  const trimmed = text.trim();
  const apply = useEffectEvent(() => {
    setSent(trimmed);
    control.setFilters({ [name]: trimmed });
  });
  useEffect(() => {
    if (trimmed === sent) {
      return;
    }
    const timer = setTimeout(() => apply(), APPLY_DELAY_MS);
    return () => clearTimeout(timer);
  }, [trimmed, sent]);

  return (
    <ConditionRow label={label}>
      <span className="relative w-80">
        <Search aria-hidden className="pointer-events-none absolute inset-y-0 left-3 my-auto size-4 text-text-muted" />
        <input
          type="search"
          aria-label={label}
          value={text}
          onChange={(event) => setText(event.target.value)}
          placeholder={placeholder}
          className={`${controlClass(true)} pl-9`}
        />
      </span>
    </ConditionRow>
  );
}
