export const PAGE_SIZES = [10, 20, 50] as const;

export type SortOption = {
  /** API의 정렬 값. 예: createdAt,desc */
  value: string;
  label: string;
};

/** 관리 목록이 받는 조건과 정렬. 첫 번째 정렬이 기본이다 */
export type ListSpec = { filters: readonly string[]; sorts: readonly [SortOption, ...SortOption[]] };

export type ListParams = { page: number; size: number; sort: string; filters: Record<string, string> };

/** 주소 쿼리를 목록 조건으로 바꾼다. 받을 수 없는 값은 기본값으로 바꾼다 (001 FR-007, FR-008) */
export function parseListParams(query: URLSearchParams, spec: ListSpec): ListParams {
  const page = Number(query.get('page'));
  const filters = spec.filters.flatMap((name) => {
    const value = query.get(name);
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
  const query = new URLSearchParams(filters);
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

/** 관리 목록 API에 보낼 쿼리 (001 api-common 3장) */
export const toApiQuery = ({ page, size, sort, filters }: ListParams): string =>
  new URLSearchParams({ ...filters, page: String(page), size: String(size), sort }).toString();
