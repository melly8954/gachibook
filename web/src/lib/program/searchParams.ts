import type { components } from '@gachibook/api-types';
import { normalizeSearch } from '@gachibook/shared';

export type ProgramLevel = components['schemas']['ProgramCard']['level'];

export const PROGRAM_LEVELS: readonly ProgramLevel[] = ['INTRO', 'BEGINNER', 'INTERMEDIATE', 'ADVANCED'];

/** C-02의 정렬. 첫 번째가 기본이다 */
export const PROGRAM_SORTS = [
  { value: 'schedule,asc', label: '가까운 일정순' },
  { value: 'publishedAt,desc', label: '최신순' },
  { value: 'price,asc', label: '가격 낮은순' },
  { value: 'price,desc', label: '가격 높은순' },
] as const;

/** C-02의 조건과 정렬. 빈 글, 빈 목록, false는 조건이 없는 것이다. 이름은 주소와 API가 같다 (007 research R10) */
export type ProgramConditions = {
  keyword: string;
  categoryId: number[];
  /** KST 날짜. 예: 2027-01-09 */
  dateFrom: string;
  dateTo: string;
  sido: string;
  regionCode: string[];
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
  const sido = /^\d{2}$/.test(query.get('sido') ?? '') ? query.get('sido')! : '';
  return {
    keyword: toKeyword(query.get('keyword')),
    categoryId: toIds(query.getAll('categoryId')),
    dateFrom,
    dateTo: dateFrom && dateTo < dateFrom ? '' : dateTo,
    sido,
    regionCode: unique(query.getAll('regionCode').filter((code) => sido && /^\d{5}$/.test(code) && code.startsWith(sido))),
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

/** 넘긴 조건만 바꾼다. 다른 시·도를 고르면 시·군·구는 비운다 */
export function changeConditions(
  current: ProgramConditions,
  changes: Partial<ProgramConditions>,
): ProgramConditions {
  const next = { ...current, ...changes };
  return next.sido === current.sido ? next : { ...next, regionCode: changes.regionCode ?? [] };
}

/** 키워드와 필터를 모두 지운다. 정렬은 둔다 */
export const resetConditions = ({ sort }: ProgramConditions): ProgramConditions => ({
  ...parseConditions(new URLSearchParams()),
  sort,
});

/** 고를 수 있는 값의 목록. 아직 받지 못한 것은 비워 둔다 */
export type KnownValues = {
  categories?: readonly { id: number }[];
  priceRanges?: readonly { id: number }[];
  regions?: readonly { sido: string; regions: readonly { regionCode: string }[] }[];
};

/** 지워지거나 숨긴 값을 조건에서 뺀다. 뺄 것이 없으면 받은 값을 그대로 돌려준다 (007 research R10) */
export function dropUnknown(conditions: ProgramConditions, known: KnownValues): ProgramConditions {
  const { categories, priceRanges, regions } = known;
  const sido = regions?.find((region) => region.sido === conditions.sido);
  const next: ProgramConditions = {
    ...conditions,
    categoryId: conditions.categoryId.filter((id) => !categories || categories.some((category) => category.id === id)),
    priceRangeId: conditions.priceRangeId.filter((id) => !priceRanges || priceRanges.some((range) => range.id === id)),
    sido: regions && !sido ? '' : conditions.sido,
    regionCode: conditions.regionCode.filter(
      (code) => !regions || sido?.regions.some(({ regionCode }) => regionCode === code),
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
