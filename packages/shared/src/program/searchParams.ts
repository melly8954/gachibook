import type { components } from '@gachibook/api-types';
import { normalizeSearch } from './recentSearches';

export type ProgramLevel = components['schemas']['ProgramCard']['level'];
export type ProgramType = components['schemas']['ProgramView']['type'];

export const PROGRAM_LEVELS: readonly ProgramLevel[] = ['INTRO', 'BEGINNER', 'INTERMEDIATE', 'ADVANCED'];

export const PROGRAM_TYPES: readonly ProgramType[] = ['SINGLE', 'COURSE'];

/** C-02의 정렬. 첫 번째가 기본이다 */
export const PROGRAM_SORTS = [
  { value: 'schedule,asc', label: '가까운 일정순' },
  { value: 'publishedAt,desc', label: '최신순' },
  { value: 'price,asc', label: '가격 낮은순' },
  { value: 'price,desc', label: '가격 높은순' },
] as const;

/** C-02의 조건과 정렬. 빈 글, 빈 목록, 0, false는 조건이 없는 것이다. 이름은 주소와 API가 같다 (007 research R10) */
export type ProgramConditions = {
  keyword: string;
  hostId: number;
  categoryId: number[];
  /** KST 날짜. 예: 2027-01-09 */
  dateFrom: string;
  dateTo: string;
  /** 전체를 고른 시·도 */
  sido: string[];
  regionCode: string[];
  type: ProgramType[];
  level: ProgramLevel[];
  priceRangeId: number[];
  bookableOnly: boolean;
  sort: (typeof PROGRAM_SORTS)[number]['value'];
};

const DEFAULT_SORT = PROGRAM_SORTS[0].value;
export const KEYWORD_MAX_LENGTH = 100;

/** 주소를 조건으로 바꾼다. 받을 수 없는 값은 뺀다 */
export function parseConditions(query: URLSearchParams): ProgramConditions {
  const dateFrom = toDate(query.get('dateFrom'));
  const dateTo = toDate(query.get('dateTo'));
  const regionCode = unique(query.getAll('regionCode').filter((code) => /^\d{5}$/.test(code)));
  return {
    keyword: toKeyword(query.get('keyword')),
    hostId: toIds(query.getAll('hostId'))[0] ?? 0,
    categoryId: toIds(query.getAll('categoryId')),
    dateFrom,
    dateTo: dateFrom && dateTo < dateFrom ? '' : dateTo,
    // 시·군·구를 고른 시·도는 전체가 아님. 전에 공유한 주소에는 둘이 함께 있음 (007 contracts/screens.md 2장)
    sido: unique(
      query.getAll('sido').filter((sido) => /^\d{2}$/.test(sido) && !regionCode.some((code) => code.startsWith(sido))),
    ),
    regionCode,
    type: PROGRAM_TYPES.filter((type) => query.getAll('type').includes(type)),
    level: PROGRAM_LEVELS.filter((level) => query.getAll('level').includes(level)),
    priceRangeId: toIds(query.getAll('priceRangeId')),
    bookableOnly: query.get('bookableOnly') === 'true',
    sort: PROGRAM_SORTS.find(({ value }) => value === query.get('sort'))?.value ?? DEFAULT_SORT,
  };
}

/** 조건을 주소 쿼리로 바꾼다. 기본값은 적지 않는다 */
export function toSearch(conditions: ProgramConditions): string {
  const query = toQuery(conditions);
  if (conditions.sort === DEFAULT_SORT) {
    query.delete('sort');
  }
  return query.toString();
}

/** 목록 API에 보낼 쿼리. 커서는 부르는 곳이 더한다 (007 program-search-api 1장) */
export const toApiQuery = (conditions: ProgramConditions): string => toQuery(conditions).toString();

/** 바꿀 조건만 넘긴다. 잇달아 누르는 버튼은 마지막에 고친 값에서 이어 바꾸게 함수로 넘긴다 */
export type ConditionChanges =
  | Partial<ProgramConditions>
  | ((current: ProgramConditions) => Partial<ProgramConditions>);

/** 넘긴 조건만 바꾼다 */
export const changeConditions = (current: ProgramConditions, changes: ConditionChanges): ProgramConditions => ({
  ...current,
  ...(typeof changes === 'function' ? changes(current) : changes),
});

/** 키워드, 호스트, 필터를 모두 지운다. 정렬은 둔다 */
export const resetConditions = ({ sort }: ProgramConditions): ProgramConditions => ({
  ...parseConditions(new URLSearchParams()),
  sort,
});

/** 고를 수 있는 값의 목록. 아직 받지 못한 것은 비워 둔다 */
export type KnownValues = {
  categories?: readonly { id: number }[];
  /** 걸린 호스트를 찾은 결과 */
  hosts?: readonly { id: number }[];
  priceRanges?: readonly { id: number }[];
  regions?: readonly { sido: string; regions: readonly { regionCode: string }[] }[];
};

/** 지워지거나 숨긴 값을 조건에서 뺀다. 뺄 것이 없으면 받은 값을 그대로 돌려준다 (007 research R10) */
export function dropUnknown(conditions: ProgramConditions, known: KnownValues): ProgramConditions {
  const { categories, hosts, priceRanges, regions } = known;
  const next: ProgramConditions = {
    ...conditions,
    hostId: !hosts || hosts.some(({ id }) => id === conditions.hostId) ? conditions.hostId : 0,
    categoryId: conditions.categoryId.filter((id) => !categories || categories.some((category) => category.id === id)),
    priceRangeId: conditions.priceRangeId.filter((id) => !priceRanges || priceRanges.some((range) => range.id === id)),
    sido: conditions.sido.filter((code) => !regions || regions.some(({ sido }) => sido === code)),
    regionCode: conditions.regionCode.filter(
      (code) => !regions || regions.some((sido) => sido.regions.some(({ regionCode }) => regionCode === code)),
    ),
  };
  return toSearch(next) === toSearch(conditions) ? conditions : next;
}

function toQuery(conditions: ProgramConditions): URLSearchParams {
  const entries = Object.entries(conditions).flatMap(([name, value]) =>
    (Array.isArray(value) ? value : [value]).filter(Boolean).map((one) => [name, String(one)]),
  );
  return new URLSearchParams(entries);
}

function toKeyword(value: string | null): string {
  const keyword = normalizeSearch((value ?? '').normalize('NFC'));
  // 길이는 서버와 같이 글자 수로 셈
  return [...keyword].length > KEYWORD_MAX_LENGTH || keyword.includes('\0') ? '' : keyword;
}

// 숫자로 바꾼 값을 다시 적어 같은 것만 받아 소수, 앞의 0, 너무 큰 수를 거름
const toIds = (values: string[]): number[] =>
  unique(values.map(Number).filter((id, index) => Number.isSafeInteger(id) && id > 0 && String(id) === values[index]));

// 2월 30일처럼 달력에 없는 날은 다시 적으면 달라지거나 읽히지 않음
function toDate(value: string | null): string {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value) || value < '0001') {
    return '';
  }
  const date = new Date(`${value}T00:00:00Z`);
  return !Number.isNaN(date.getTime()) && date.toISOString().startsWith(value) ? value : '';
}

const unique = <T,>(values: T[]): T[] => [...new Set(values)];
