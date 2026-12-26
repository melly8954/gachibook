'use client';

import type { components } from '@gachibook/api-types';
import { formatPriceRange, kstDateAfter, PROGRAM_LABELS, quickDateRange, type QuickDate } from '@gachibook/shared';
import type { UseQueryResult } from '@tanstack/react-query';
import { useEffect, useId, useRef, useState } from 'react';

import { controlClass } from '@/components/form/fieldStyle';
import { Select } from '@/components/form/Select';
import { filterChipClass, FilterMenu } from '@/components/list/FilterMenu';
import { QueryView } from '@/components/list/QueryView';
import { PROGRAM_LEVELS, type ProgramConditions } from '@/lib/program/searchParams';

type Schemas = components['schemas'];

/** 서버에서 받는 고를 값 */
export type FilterOptions = {
  categories: UseQueryResult<Schemas['PublicCategoryList']>;
  regions: UseQueryResult<Schemas['ProgramRegionList']>;
  priceRanges: UseQueryResult<Schemas['PublicPriceRangeList']>;
};

export const QUICK_DATES: { value: QuickDate; label: string }[] = [
  { value: 'today', label: '오늘' },
  { value: 'weekend', label: '이번 주말' },
  { value: 'nextWeek', label: '다음 주' },
];

type ProgramFiltersProps = {
  conditions: ProgramConditions;
  options: FilterOptions;
  onChange: (changes: Partial<ProgramConditions>) => void;
};

/** C-02의 필터. 고르는 즉시 적용한다 (001 FR-018) */
export function ProgramFilters({ conditions, options, onChange }: ProgramFiltersProps) {
  const { categoryId, dateFrom, dateTo, sido, regionCode, level, priceRangeId, bookableOnly } = conditions;
  return (
    // 칩의 누르는 영역이 잘리지 않게 위아래를 띄우고, 휴대폰 폭에서는 화면 끝까지 밀리게 함
    <div className="-mx-4 flex gap-2 overflow-x-auto px-4 py-1.5 [scrollbar-width:none] md:-mx-1 md:px-1">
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
      <FilterMenu name="날짜" count={dateFrom || dateTo ? 1 : 0}>
        <DateChoice dateFrom={dateFrom} dateTo={dateTo} onChange={onChange} />
      </FilterMenu>
      <FilterMenu name="지역" count={regionCode.length || (sido ? 1 : 0)}>
        <QueryView query={options.regions}>
          {({ items }) => (
            <>
              <Select
                aria-label="시·도"
                value={sido}
                onChange={(event) => onChange({ sido: event.target.value })}
              >
                <option value="">전체</option>
                {items.map((region) => (
                  <option key={region.sido} value={region.sido}>
                    {region.name}
                  </option>
                ))}
              </Select>
              <CheckList
                options={(items.find((region) => region.sido === sido)?.regions ?? []).map((region) => ({
                  value: region.regionCode,
                  label: region.name,
                }))}
                selected={regionCode}
                onChange={(selected) => onChange({ regionCode: selected })}
              />
            </>
          )}
        </QueryView>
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
        onClick={() => onChange({ bookableOnly: !bookableOnly })}
        className={filterChipClass(bookableOnly)}
      >
        예약 가능한 것만
      </button>
    </div>
  );
}

type CheckListProps<T> = {
  options: { value: T; label: string }[];
  selected: T[];
  onChange: (selected: T[]) => void;
};

function CheckList<T extends string | number>({ options, selected, onChange }: CheckListProps<T>) {
  // 주소를 거쳐 돌아오는 값은 한 박자 늦으므로, 누른 칸이 되돌아 보이거나 잇달아 고른 값이 빠지지 않게 따로 둠
  const [checked, setChecked] = useState(selected);
  const [applied, setApplied] = useState(selected.join());
  if (applied !== selected.join()) {
    setApplied(selected.join());
    setChecked(selected);
  }
  const toggle = (value: T, isOn: boolean) => {
    const next = isOn ? [...checked, value] : checked.filter((one) => one !== value);
    setChecked(next);
    onChange(next);
  };
  return (
    <ul>
      {options.map(({ value, label }) => (
        <li key={value}>
          <label className="flex min-h-12 cursor-pointer items-center gap-2.5">
            <input
              type="checkbox"
              checked={checked.includes(value)}
              onChange={(event) => toggle(value, event.target.checked)}
              className="size-5 shrink-0 accent-primary"
            />
            {label}
          </label>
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
