import type { components } from '@gachibook/api-types';
import {
  formatPriceRange,
  PROGRAM_LABELS,
  PROGRAM_LEVELS,
  QUICK_DATES,
  quickDateRange,
  type ProgramConditions,
} from '@gachibook/shared';
import type { UseQueryResult } from '@tanstack/react-query';
import { ScrollView, View } from 'react-native';

import { DateRangeCalendar } from '@/components/form/DateRangeCalendar';
import { Chip } from '@/components/list/Chip';
import { FilterMenu } from '@/components/list/FilterMenu';
import { CheckList } from '@/components/list/OptionList';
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
  onChange: (changes: Partial<ProgramConditions>) => void;
};

/** C-02의 필터. 고르는 즉시 적용한다 (001 FR-018) */
export function ProgramFilters({ conditions, options, onChange }: ProgramFiltersProps) {
  const { categoryId, dateFrom, dateTo, sido, regionCode, level, priceRangeId, bookableOnly } = conditions;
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
      <FilterMenu name="지역" count={regionCode.length || (sido ? 1 : 0)}>
        <QueryView query={options.regions}>
          {({ items }) => (
            <>
              <View className="flex-row flex-wrap gap-x-2 gap-y-3 py-2">
                {[{ sido: '', name: '전체' }, ...items].map((region) => (
                  <Chip
                    key={region.sido}
                    selected={region.sido === sido}
                    onPress={() => onChange({ sido: region.sido })}
                  >
                    {region.name}
                  </Chip>
                ))}
              </View>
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
      <Chip selected={bookableOnly} onPress={() => onChange({ bookableOnly: !bookableOnly })}>
        예약 가능한 것만
      </Chip>
    </ScrollView>
  );
}
