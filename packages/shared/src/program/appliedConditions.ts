import type { components } from '@gachibook/api-types';

import { formatDate } from '../format/date';
import { formatPriceRange } from '../format/priceRange';
import { PROGRAM_LABELS } from '../status/labels';

import { shortSidoName } from './regions';
import type { ConditionChanges, ProgramConditions } from './searchParams';

type Schemas = components['schemas'];

/** 목록 위에 보일 조건 하나 */
type AppliedCondition = { label: string; onRemove: () => void };

/** 이름을 찾을 목록. 아직 받지 못한 목록의 조건은 이름을 알 수 없어 빼 둔다 */
type Names = {
  hosts?: Schemas['HostName'][];
  categories?: Schemas['PublicCategory'][];
  regions?: Schemas['Sido'][];
  priceRanges?: Schemas['PublicPriceRange'][];
};

/** 걸린 조건마다 이름과 그 조건만 해제하는 동작을 만든다 (001 FR-019) */
export function appliedConditions(
  conditions: ProgramConditions,
  { hosts = [], categories = [], regions = [], priceRanges = [] }: Names,
  onChange: (changes: ConditionChanges) => void,
): AppliedCondition[] {
  const { keyword, hostId, categoryId, dateFrom, dateTo, sido, regionCode, type, level, priceRangeId, bookableOnly } =
    conditions;
  const applied: AppliedCondition[] = [];
  const add = (label: string, changes: ConditionChanges) =>
    applied.push({ label, onRemove: () => onChange(changes) });

  if (keyword) {
    add(`"${keyword}"`, { keyword: '' });
  }
  for (const { activityName } of hosts.filter(({ id }) => id === hostId)) {
    add(`호스트: ${activityName}`, { hostId: 0 });
  }
  for (const { id, name } of categories.filter((category) => categoryId.includes(category.id))) {
    add(name, (current) => ({ categoryId: current.categoryId.filter((one) => one !== id) }));
  }
  if (dateFrom || dateTo) {
    add(dateRangeLabel(dateFrom, dateTo), { dateFrom: '', dateTo: '' });
  }
  for (const region of regions) {
    // 이름이 같은 구가 있어 시·도를 붙임 (007 C-02)
    const sidoName = shortSidoName(region.name);
    if (sido.includes(region.sido)) {
      add(`${sidoName} 전체`, (current) => ({ sido: current.sido.filter((one) => one !== region.sido) }));
    }
    for (const { regionCode: code, name } of region.regions.filter((one) => regionCode.includes(one.regionCode))) {
      add(`${sidoName} ${name}`, (current) => ({ regionCode: current.regionCode.filter((one) => one !== code) }));
    }
  }
  for (const one of type) {
    add(PROGRAM_LABELS.type[one], (current) => ({ type: current.type.filter((other) => other !== one) }));
  }
  for (const one of level) {
    add(PROGRAM_LABELS.level[one], (current) => ({ level: current.level.filter((other) => other !== one) }));
  }
  for (const { id, lowerBound, upperBound } of priceRanges.filter((range) => priceRangeId.includes(range.id))) {
    add(formatPriceRange(lowerBound, upperBound), (current) => ({
      priceRangeId: current.priceRangeId.filter((one) => one !== id),
    }));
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
