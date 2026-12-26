import type { components } from '@gachibook/api-types';

import { formatDate } from '../format/date';
import { formatPriceRange } from '../format/priceRange';
import { PROGRAM_LABELS } from '../status/labels';

import type { ProgramConditions } from './searchParams';

type Schemas = components['schemas'];

/** 목록 위에 보일 조건 하나 */
type AppliedCondition = { label: string; onRemove: () => void };

/** 이름을 찾을 목록. 아직 받지 못한 목록의 조건은 이름을 알 수 없어 빼 둔다 */
type Names = {
  categories?: Schemas['PublicCategory'][];
  regions?: Schemas['Sido'][];
  priceRanges?: Schemas['PublicPriceRange'][];
};

/** 걸린 조건마다 이름과 그 조건만 해제하는 동작을 만든다 (001 FR-019) */
export function appliedConditions(
  conditions: ProgramConditions,
  { categories = [], regions = [], priceRanges = [] }: Names,
  onChange: (changes: Partial<ProgramConditions>) => void,
): AppliedCondition[] {
  const { keyword, categoryId, dateFrom, dateTo, sido, regionCode, level, priceRangeId, bookableOnly } = conditions;
  const applied: AppliedCondition[] = [];
  const add = (label: string, changes: Partial<ProgramConditions>) =>
    applied.push({ label, onRemove: () => onChange(changes) });

  if (keyword) {
    add(`검색어: ${keyword}`, { keyword: '' });
  }
  for (const { id, name } of categories.filter((category) => categoryId.includes(category.id))) {
    add(`카테고리: ${name}`, { categoryId: categoryId.filter((one) => one !== id) });
  }
  if (dateFrom || dateTo) {
    add(`날짜: ${dateRangeLabel(dateFrom, dateTo)}`, { dateFrom: '', dateTo: '' });
  }
  const region = regions.find((one) => one.sido === sido);
  if (region && regionCode.length === 0) {
    add(`지역: ${region.name}`, { sido: '' });
  }
  for (const { regionCode: code, name } of region?.regions.filter((one) => regionCode.includes(one.regionCode)) ?? []) {
    add(`지역: ${region?.name} ${name}`, { regionCode: regionCode.filter((one) => one !== code) });
  }
  for (const one of level) {
    add(`난이도: ${PROGRAM_LABELS.level[one]}`, { level: level.filter((other) => other !== one) });
  }
  for (const { id, lowerBound, upperBound } of priceRanges.filter((range) => priceRangeId.includes(range.id))) {
    add(`가격대: ${formatPriceRange(lowerBound, upperBound)}`, {
      priceRangeId: priceRangeId.filter((one) => one !== id),
    });
  }
  if (bookableOnly) {
    add('예약 가능한 것만', { bookableOnly: false });
  }
  return applied;
}

function dateRangeLabel(from: string, to: string): string {
  if (from === to) {
    return formatDate(from);
  }
  return `${from && `${formatDate(from)} `}~${to && ` ${formatDate(to)}`}`;
}
