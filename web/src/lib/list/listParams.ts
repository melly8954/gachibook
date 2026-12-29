export const PAGE_SIZES = [10, 20, 50] as const;

export type SortOption = {
  /** API의 정렬 값. 예: createdAt,desc */
  value: string;
  label: string;
};

/** 관리 목록이 받는 조건과 정렬. 첫 번째 정렬이 기본이다 */
export type ListSpec = {
  filters: readonly string[];
  sorts: readonly [SortOption, ...SortOption[]];
  /** 처음 열 때 이미 적용된 조건. 해제하면 주소와 API에 `ALL`을 적는다 (예: 005 A-04의 "심사 중") */
  defaults?: Readonly<Record<string, string>>;
  /** 값을 여러 개 고르는 조건. 값은 쉼표로 이어 두고, 주소와 API에는 같은 이름을 여러 번 적는다 */
  multiple?: readonly string[];
};

/** 처음부터 적용된 조건을 해제했다는 값 */
export const ALL = 'ALL';

export type ListParams = { page: number; size: number; sort: string; filters: Record<string, string> };

const splitMultiple = (entries: [string, string][], { multiple = [] }: Pick<ListSpec, 'multiple'>) =>
  entries.flatMap(([name, value]) =>
    multiple.includes(name) ? value.split(',').map((each) => [name, each]) : [[name, value]],
  );

/** 주소 쿼리를 목록 조건으로 바꾼다. 받을 수 없는 값은 기본값으로 바꾼다 (001 FR-007, FR-008) */
export function parseListParams(query: URLSearchParams, spec: ListSpec): ListParams {
  const page = Number(query.get('page'));
  const filters = spec.filters.flatMap((name) => {
    const given = spec.multiple?.includes(name) ? query.getAll(name).filter(Boolean).join() : query.get(name);
    const value = given || spec.defaults?.[name];
    return value ? [[name, value]] : [];
  });
  return {
    page: Number.isInteger(page) && page > 0 ? page : 1,
    size: PAGE_SIZES.find((size) => String(size) === query.get('size')) ?? PAGE_SIZES[0],
    sort: (spec.sorts.find(({ value }) => value === query.get('sort')) ?? spec.sorts[0]).value,
    filters: Object.fromEntries(filters),
  };
}

/** 목록 조건을 주소 쿼리로 바꾼다. 기본값은 적지 않는다 */
export function toListSearch({ page, size, sort, filters }: ListParams, spec: ListSpec): string {
  const changed = Object.entries(filters).filter(([name, value]) => value !== spec.defaults?.[name]);
  const query = new URLSearchParams(splitMultiple(changed, spec));
  if (sort !== spec.sorts[0].value) {
    query.set('sort', sort);
  }
  if (size !== PAGE_SIZES[0]) {
    query.set('size', String(size));
  }
  if (page !== 1) {
    query.set('page', String(page));
  }
  return query.toString();
}

/** 조건을 바꾼다. 빈 값이면 그 조건을 뺀다 */
export function changeFilters(current: ListParams['filters'], changes: ListParams['filters'], spec: ListSpec) {
  const entries = Object.entries({ ...current, ...changes }).map(([name, value]) => [
    name,
    value || (spec.defaults?.[name] ? ALL : ''),
  ]);
  return Object.fromEntries(entries.filter(([, value]) => value)) as ListParams['filters'];
}

/** 조건 칸에 보일 값. 해제한 조건은 비어 있다 */
export const filterValue = ({ filters }: ListParams, name: string, spec: ListSpec): string =>
  spec.defaults?.[name] && filters[name] === ALL ? '' : (filters[name] ?? '');

/** 처음 열었을 때의 조건 그대로인지 여부 */
export const isInitialFilters = ({ filters }: ListParams, { defaults = {} }: ListSpec): boolean =>
  Object.keys({ ...defaults, ...filters }).every((name) => filters[name] === defaults[name]);

/** 관리 목록 API에 보낼 쿼리 (001 api-common 3장) */
export const toApiQuery = (
  { page, size, sort, filters }: ListParams,
  { multiple }: Pick<ListSpec, 'multiple'> = {},
): string =>
  new URLSearchParams([
    ...splitMultiple(Object.entries(filters), { multiple }),
    ['page', String(page)],
    ['size', String(size)],
    ['sort', sort],
  ]).toString();
