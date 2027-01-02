import { expect, it } from 'vitest';

import {
  changeFilters,
  filterValue,
  isInitialFilters,
  parseListParams,
  toApiQuery,
  toListSearch,
  type ListSpec,
} from './listParams';

const SPEC: ListSpec = {
  filters: ['keyword', 'status'],
  sorts: [
    { value: 'createdAt,desc', label: '최근순' },
    { value: 'title,asc', label: '제목순' },
  ],
};

it('주소가 비었으면 기본값이다', () => {
  expect(parseListParams(new URLSearchParams(), SPEC)).toEqual({ page: 1, size: 10, sort: 'createdAt,desc', filters: {} });
  expect(toListSearch(parseListParams(new URLSearchParams(), SPEC), SPEC)).toBe('');
});

it('주소와 목록 조건을 오가도 같다', () => {
  const search = 'keyword=%EB%8F%84%EC%9E%90%EA%B8%B0&sort=title%2Casc&size=20&page=3';
  const params = parseListParams(new URLSearchParams(search), SPEC);
  expect(params).toEqual({ page: 3, size: 20, sort: 'title,asc', filters: { keyword: '도자기' } });
  expect(toListSearch(params, SPEC)).toBe(search);
});

it('손으로 고친 이상한 값은 기본값으로 바꾼다', () => {
  const params = parseListParams(new URLSearchParams('page=0&size=15&sort=password,asc&keyword=&other=1'), SPEC);
  expect(params).toEqual({ page: 1, size: 10, sort: 'createdAt,desc', filters: {} });
});

it('처음부터 적용된 조건은 주소에 적지 않고, 해제하면 ALL을 적는다', () => {
  const spec: ListSpec = { ...SPEC, defaults: { status: 'PENDING' } };
  const first = parseListParams(new URLSearchParams(), spec);
  expect(first.filters).toEqual({ status: 'PENDING' });
  expect(toListSearch(first, spec)).toBe('');
  expect(isInitialFilters(first, spec)).toBe(true);

  const all = { ...first, filters: changeFilters(first.filters, { status: '' }, spec) };
  expect(toListSearch(all, spec)).toBe('status=ALL');
  expect(filterValue(all, 'status', spec)).toBe('');
  expect(isInitialFilters(all, spec)).toBe(false);
  expect(parseListParams(new URLSearchParams('status=ALL'), spec)).toEqual(all);
});

it('여러 값을 고르는 조건은 주소와 API에 같은 이름을 되풀이해 적는다', () => {
  const spec: ListSpec = { ...SPEC, multiple: ['status'] };
  const params = parseListParams(new URLSearchParams('status=OPEN&status=CLOSED&keyword=a,b'), spec);
  expect(params.filters).toEqual({ keyword: 'a,b', status: 'OPEN,CLOSED' });
  expect(toListSearch(params, spec)).toBe('keyword=a%2Cb&status=OPEN&status=CLOSED');
  expect(toApiQuery(params, spec)).toContain('status=OPEN&status=CLOSED');
});
