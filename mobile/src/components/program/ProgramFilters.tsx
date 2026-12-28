import type { components } from '@gachibook/api-types';
import {
  formatPriceRange,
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
import { useState } from 'react';
import { Pressable, ScrollView, View } from 'react-native';

import { DateRangeCalendar } from '@/components/form/DateRangeCalendar';
import { Chip } from '@/components/list/Chip';
import { FilterMenu } from '@/components/list/FilterMenu';
import { CheckList, OptionRow, usePicked } from '@/components/list/OptionList';
import { QueryView } from '@/components/list/QueryView';
import { AppText } from '@/components/ui/AppText';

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
    <ScrollView
      horizontal
      showsHorizontalScrollIndicator={false}
      keyboardShouldPersistTaps="handled"
      className="-mx-4 grow-0"
      // 칩의 누르는 영역이 잘리지 않게 위아래를 띄움
      contentContainerClassName="gap-2 px-4 py-1.5"
    >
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
        <View className="gap-3 py-2">
          <View className="flex-row flex-wrap gap-2">
            {QUICK_DATES.map(({ value, label }) => {
              const range = quickDateRange(value);
              const isSelected = range.dateFrom === dateFrom && range.dateTo === dateTo;
              return (
                <Chip
                  key={value}
                  selected={isSelected}
                  onPress={() => onChange(isSelected ? { dateFrom: '', dateTo: '' } : range)}
                >
                  {label}
                </Chip>
              );
            })}
          </View>
          <DateRangeCalendar dateFrom={dateFrom} dateTo={dateTo} onChange={onChange} />
        </View>
      </FilterMenu>
      <FilterMenu name="지역" count={sido.length + regionCode.length}>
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
      <Chip selected={bookableOnly} onPress={() => onChange((current) => ({ bookableOnly: !current.bookableOnly }))}>
        예약 가능한 것만
      </Chip>
    </ScrollView>
  );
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
    return <AppText tone="muted">고를 수 있는 지역이 없어요.</AppText>;
  }
  const isWhole = picked.sido.includes(shown.sido);
  const toggle = (code: string) => {
    const next = toggleRegion(picked, code);
    setPicked(next);
    onChange(next);
  };
  return (
    // 창의 여백과 스크롤 대신 칸마다 따로 스크롤함
    <View className="-mx-4 -my-2 h-80 flex-row">
      <ScrollView nestedScrollEnabled className="w-32 grow-0 bg-surface">
        {items.map(({ sido, name }) => {
          const isShown = sido === shown.sido;
          const count = countIn(sido);
          return (
            <Pressable
              key={sido}
              accessibilityRole="button"
              accessibilityLabel={count > 0 ? `${shortSidoName(name)} ${count}` : shortSidoName(name)}
              accessibilityState={{ selected: isShown }}
              onPress={() => setShownCode(sido)}
              className={`min-h-12 flex-row items-center justify-between px-4 ${isShown ? 'bg-card' : ''}`}
            >
              <AppText bold={isShown}>{shortSidoName(name)}</AppText>
              {count > 0 && (
                <AppText variant="label" tone="primary">
                  {String(count)}
                </AppText>
              )}
            </Pressable>
          );
        })}
      </ScrollView>
      <View className="flex-1">
        <View className="border-b border-divider px-4">
          <OptionRow
            role="checkbox"
            label={`${shortSidoName(shown.name)} 전체`}
            checked={isWhole}
            isPartial={!isWhole && countIn(shown.sido) > 0}
            onPress={() => toggle(shown.sido)}
          />
        </View>
        {/* 시·도를 바꾸면 처음부터 보임 */}
        <ScrollView key={shown.sido} nestedScrollEnabled contentContainerClassName="px-4 pb-2">
          {shown.regions.map(({ regionCode, name }) => (
            <OptionRow
              key={regionCode}
              role="checkbox"
              label={name}
              checked={picked.regionCode.includes(regionCode)}
              onPress={() => toggle(regionCode)}
            />
          ))}
        </ScrollView>
      </View>
    </View>
  );
}
