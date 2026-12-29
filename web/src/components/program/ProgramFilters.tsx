'use client';

import type { components } from '@gachibook/api-types';
import {
  formatPriceRange,
  kstDateAfter,
  PROGRAM_LABELS,
  PROGRAM_LEVELS,
  PROGRAM_TYPES,
  QUICK_DATES,
  quickDateRange,
  shortSidoName,
  toggleRegion,
  type ConditionChanges,
  type PickedRegions,
  type ProgramConditions,
} from '@gachibook/shared';
import type { UseQueryResult } from '@tanstack/react-query';
import { useEffect, useId, useRef, useState } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { filterChipClass, FilterMenu } from '@/components/list/FilterMenu';
import { QueryView } from '@/components/list/QueryView';

type Schemas = components['schemas'];

/** 서버에서 받는 고를 값 */
export type FilterOptions = {
  categories: UseQueryResult<Schemas['PublicCategoryList']>;
  regions: UseQueryResult<Schemas['ProgramRegionList']>;
  priceRanges: UseQueryResult<Schemas['PublicPriceRangeList']>;
};

type ProgramFiltersProps = {
  conditions: ProgramConditions;
  options: FilterOptions;
  onChange: (changes: ConditionChanges) => void;
};

/** C-02의 필터. 고르는 즉시 적용한다 (001 FR-018) */
export function ProgramFilters({ conditions, options, onChange }: ProgramFiltersProps) {
  const { categoryId, dateFrom, dateTo, sido, regionCode, type, level, priceRangeId, bookableOnly } = conditions;
  return (
    // 칩의 누르는 영역이 잘리지 않게 위아래를 띄우고, 휴대폰 폭에서는 화면 끝까지 밀리게 함
    <div className="-mx-4 flex gap-2 overflow-x-auto px-4 py-1.5 [scrollbar-width:none] md:-mx-1 md:px-1">
      {/* 넓은 화면은 CategoryChips를 쓰고, 카테고리를 받지 못했을 때만 여기서 다시 시도하게 함 */}
      <div className={`contents ${options.categories.isError ? '' : 'md:hidden'}`}>
        <FilterMenu name="카테고리" count={categoryId.length}>
          <QueryView query={options.categories}>
            {({ items }) => (
              <CheckList
                options={items.map(({ id, name }) => ({ value: id, label: name }))}
                selected={categoryId}
                onChange={(selected) => onChange({ categoryId: selected })}
              />
            )}
          </QueryView>
        </FilterMenu>
      </div>
      <FilterMenu name="날짜" count={dateFrom || dateTo ? 1 : 0}>
        <DateChoice dateFrom={dateFrom} dateTo={dateTo} onChange={onChange} />
      </FilterMenu>
      <FilterMenu name="지역" count={sido.length + regionCode.length} isSplit>
        <QueryView query={options.regions}>
          {({ items }) => <RegionChoice items={items} selected={{ sido, regionCode }} onChange={onChange} />}
        </QueryView>
      </FilterMenu>
      <FilterMenu name="유형" count={type.length}>
        <CheckList
          options={PROGRAM_TYPES.map((value) => ({ value, label: PROGRAM_LABELS.type[value] }))}
          selected={type}
          onChange={(selected) => onChange({ type: selected })}
        />
      </FilterMenu>
      <FilterMenu name="난이도" count={level.length}>
        <CheckList
          options={PROGRAM_LEVELS.map((value) => ({ value, label: PROGRAM_LABELS.level[value] }))}
          selected={level}
          onChange={(selected) => onChange({ level: selected })}
        />
      </FilterMenu>
      <FilterMenu name="가격대" count={priceRangeId.length}>
        <QueryView query={options.priceRanges}>
          {({ items }) => (
            <CheckList
              options={items.map(({ id, lowerBound, upperBound }) => ({
                value: id,
                label: formatPriceRange(lowerBound, upperBound),
              }))}
              selected={priceRangeId}
              onChange={(selected) => onChange({ priceRangeId: selected })}
            />
          )}
        </QueryView>
      </FilterMenu>
      <button
        type="button"
        aria-pressed={bookableOnly}
        onClick={() => onChange((current) => ({ bookableOnly: !current.bookableOnly }))}
        className={filterChipClass(bookableOnly)}
      >
        예약 가능한 것만
      </button>
    </div>
  );
}

type CategoryChipsProps = {
  items: Schemas['PublicCategory'][];
  selected: number[];
  onChange: (changes: ConditionChanges) => void;
};

/** 넓은 화면에서 필터 위에 펼쳐 두는 카테고리 (ui-design 8장 "필터 고르기") */
export function CategoryChips({ items, selected, onChange }: CategoryChipsProps) {
  const toggle = (id: number) =>
    onChange(({ categoryId }) => ({
      categoryId: categoryId.includes(id) ? categoryId.filter((one) => one !== id) : [...categoryId, id],
    }));
  return (
    <div role="group" aria-label="카테고리" className="hidden flex-wrap gap-2 md:flex">
      <button
        type="button"
        aria-pressed={selected.length === 0}
        onClick={() => onChange({ categoryId: [] })}
        className={filterChipClass(selected.length === 0)}
      >
        전체
      </button>
      {items.map(({ id, name }) => (
        <button
          key={id}
          type="button"
          aria-pressed={selected.includes(id)}
          onClick={() => toggle(id)}
          className={filterChipClass(selected.includes(id))}
        >
          {name}
        </button>
      ))}
    </div>
  );
}

/** 주소를 거쳐 돌아오는 값은 한 박자 늦으므로, 누른 칸이 되돌아 보이거나 잇달아 고른 값이 빠지지 않게 따로 든다 */
function usePicked<T>(selected: T): [T, (picked: T) => void] {
  const [picked, setPicked] = useState(selected);
  const [applied, setApplied] = useState(JSON.stringify(selected));
  if (applied !== JSON.stringify(selected)) {
    setApplied(JSON.stringify(selected));
    setPicked(selected);
  }
  return [picked, setPicked];
}

type RegionChoiceProps = {
  items: Schemas['Sido'][];
  selected: PickedRegions;
  onChange: (changes: PickedRegions) => void;
};

/** 왼쪽의 시·도를 누르고 오른쪽에서 전체나 시·군·구를 고른다. 여러 시·도에서 함께 고를 수 있다 (007 C-02) */
function RegionChoice({ items, selected, onChange }: RegionChoiceProps) {
  const [picked, setPicked] = usePicked(selected);
  const countIn = (code: string) =>
    picked.sido.includes(code) ? 1 : picked.regionCode.filter((one) => one.startsWith(code)).length;
  const [shownCode, setShownCode] = useState(() => (items.find(({ sido }) => countIn(sido) > 0) ?? items[0])?.sido);
  const shown = items.find(({ sido }) => sido === shownCode);
  if (!shown) {
    return <p className="p-4 text-text-muted">고를 수 있는 지역이 없어요.</p>;
  }
  const isWhole = picked.sido.includes(shown.sido);
  const toggle = (code: string) => {
    const next = toggleRegion(picked, code);
    setPicked(next);
    onChange(next);
  };
  return (
    <div className="grid h-full grid-cols-[130px_minmax(0,1fr)]">
      <div role="group" aria-label="시·도" className="overflow-y-auto overscroll-contain border-r border-divider bg-surface">
        {items.map(({ sido, name }) => (
          <button
            key={sido}
            type="button"
            aria-pressed={sido === shown.sido}
            onClick={() => setShownCode(sido)}
            className={`flex h-12 w-full items-center justify-between px-4 text-left ${sido === shown.sido ? 'bg-card font-bold' : ''}`}
          >
            {shortSidoName(name)}{' '}
            {countIn(sido) > 0 && <span className="text-label text-primary">{countIn(sido)}</span>}
          </button>
        ))}
      </div>
      {/* 시·도를 바꾸면 처음부터 보임 */}
      <div key={shown.sido} className="overflow-y-auto overscroll-contain px-4 pb-2">
        <div className="sticky top-0 border-b border-divider bg-card font-bold">
          <CheckRow
            label={`${shortSidoName(shown.name)} 전체`}
            checked={isWhole}
            isPartial={!isWhole && countIn(shown.sido) > 0}
            onChange={() => toggle(shown.sido)}
          />
        </div>
        {shown.regions.map(({ regionCode, name }) => (
          <CheckRow
            key={regionCode}
            label={name}
            checked={picked.regionCode.includes(regionCode)}
            onChange={() => toggle(regionCode)}
          />
        ))}
      </div>
    </div>
  );
}

type CheckRowProps = { label: string; checked: boolean; isPartial?: boolean; onChange: (isOn: boolean) => void };

function CheckRow({ label, checked, isPartial = false, onChange }: CheckRowProps) {
  return (
    <label className="flex min-h-12 cursor-pointer items-center gap-2.5">
      <input
        ref={(input) => {
          if (input) {
            // 일부 선택은 속성으로 적을 수 없음
            input.indeterminate = isPartial;
          }
        }}
        type="checkbox"
        checked={checked}
        onChange={(event) => onChange(event.target.checked)}
        className="size-5 shrink-0 accent-primary"
      />
      {label}
    </label>
  );
}

type CheckListProps<T> = {
  options: { value: T; label: string }[];
  selected: T[];
  onChange: (selected: T[]) => void;
};

function CheckList<T extends string | number>({ options, selected, onChange }: CheckListProps<T>) {
  const [checked, setChecked] = usePicked(selected);
  const toggle = (value: T, isOn: boolean) => {
    const next = isOn ? [...checked, value] : checked.filter((one) => one !== value);
    setChecked(next);
    onChange(next);
  };
  return (
    <ul>
      {options.map(({ value, label }) => (
        <li key={value}>
          <CheckRow label={label} checked={checked.includes(value)} onChange={(isOn) => toggle(value, isOn)} />
        </li>
      ))}
    </ul>
  );
}

type DateRange = Pick<ProgramConditions, 'dateFrom' | 'dateTo'>;

function DateChoice({ dateFrom, dateTo, onChange }: DateRange & { onChange: (range: Partial<DateRange>) => void }) {
  const today = kstDateAfter(0);
  return (
    <div className="flex flex-col gap-4 py-2">
      <div className="flex gap-2">
        {QUICK_DATES.map(({ value, label }) => {
          const range = quickDateRange(value);
          const isSelected = range.dateFrom === dateFrom && range.dateTo === dateTo;
          return (
            <button
              key={value}
              type="button"
              aria-pressed={isSelected}
              onClick={() => onChange(isSelected ? { dateFrom: '', dateTo: '' } : range)}
              className={filterChipClass(isSelected)}
            >
              {label}
            </button>
          );
        })}
      </div>
      <div className="grid grid-cols-2 gap-2">
        <DateInput
          label="시작일"
          value={dateFrom}
          min={today}
          onChange={(value) => onChange({ dateFrom: value, dateTo: dateTo < value ? '' : dateTo })}
        />
        <DateInput
          label="종료일"
          value={dateTo}
          min={dateFrom > today ? dateFrom : today}
          onChange={(value) => onChange({ dateTo: value })}
        />
      </div>
    </div>
  );
}

type DateInputProps = { label: string; value: string; min: string; onChange: (value: string) => void };

function DateInput({ label, value, min, onChange }: DateInputProps) {
  const id = useId();
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => {
    if (input.current) {
      input.current.value = value;
    }
  }, [value]);
  return (
    <div>
      <label htmlFor={id} className="mb-1 block text-caption text-text-muted">
        {label}
      </label>
      <input
        ref={input}
        id={id}
        type="date"
        defaultValue={value}
        min={min}
        max="9999-12-31"
        // 키보드로 연도를 치는 동안의 0002년 같은 값은 적용하지 않음
        onChange={({ target }) => (!target.value || target.value >= min) && onChange(target.value)}
        onBlur={({ target }) => {
          // 적용하지 않은 값이 칸에 남아 조건과 다르게 보이지 않게 함
          target.value = value;
        }}
        className={controlClass(false)}
      />
    </div>
  );
}
