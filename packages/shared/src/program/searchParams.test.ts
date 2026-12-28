import { describe, expect, it } from 'vitest';

import { changeConditions, dropUnknown, parseConditions, resetConditions, toApiQuery, toSearch } from './searchParams';

const parse = (search: string) => parseConditions(new URLSearchParams(search));
/** 주소를 읽어 다시 적은 값 */
const reopened = (search: string) => decodeURIComponent(toSearch(parse(search)));

describe('C-02의 주소 (007 contracts/screens.md 2장)', () => {
  it('시·군·구를 고른 시·도는 전체로 보지 않아, 전에 공유한 주소도 고른 곳만 연다', () => {
    expect(reopened('sido=11&regionCode=11440')).toBe('regionCode=11440');
    expect(reopened('sido=11&regionCode=11440&sido=26')).toBe('sido=26&regionCode=11440');
  });

  it('주소와 조건을 오가도 같다', () => {
    const search =
      'keyword=도자기&hostId=7&categoryId=1&categoryId=4&dateFrom=2027-01-09&dateTo=2027-01-10&sido=26&sido=41' +
      '&regionCode=11440&regionCode=11680&type=SINGLE&type=COURSE&level=INTRO&level=BEGINNER&priceRangeId=2&bookableOnly=true&sort=price,asc';
    expect(reopened(search)).toBe(search);
    expect(parse(search)).toMatchObject({ categoryId: [1, 4], level: ['INTRO', 'BEGINNER'], bookableOnly: true });
  });

  it('기본값은 적지 않는다', () => {
    expect(reopened('')).toBe('');
    expect(reopened('sort=schedule,asc&bookableOnly=false&keyword=')).toBe('');
  });

  it('API에는 정렬을 늘 적는다', () => {
    expect(decodeURIComponent(toApiQuery(parse('sido=11')))).toBe('sido=11&sort=schedule,asc');
  });

  it.each([
    'keyword=%20%20',
    `keyword=${'가'.repeat(101)}`,
    'keyword=%00',
    'categoryId=a&categoryId=0&categoryId=-1&categoryId=1.5&categoryId=99999999999999999999',
    'dateFrom=2027-02-30&dateTo=내일',
    'dateFrom=0000-01-01',
    'sido=서울',
    'sido=1',
    'regionCode=1144',
    'type=ONCE',
    'hostId=0&hostId=a',
    'level=EXPERT',
    'priceRangeId=',
    'bookableOnly=1',
    'sort=password,asc',
    'cursor=abc',
    'other=1',
  ])('받을 수 없는 값은 뺀다: %s', (search) => {
    expect(reopened(search)).toBe('');
  });

  it('받을 수 있는 값은 남기고, 되풀이한 값은 한 번만 둔다', () => {
    expect(reopened('categoryId=1&categoryId=a&categoryId=1')).toBe('categoryId=1');
    expect(reopened('dateFrom=2027-01-10&dateTo=2027-01-09')).toBe('dateFrom=2027-01-10');
    expect(reopened('sido=11&sido=11&sido=1')).toBe('sido=11');
  });
});

describe('조건 바꾸기', () => {
  it('넘긴 조건만 바꾸고, 함수로 넘기면 지금 값에서 이어 바꾼다', () => {
    const current = parse('categoryId=1');
    const next = changeConditions(current, ({ categoryId }) => ({ categoryId: [...categoryId, 2] }));
    expect(toSearch(changeConditions(next, { bookableOnly: true }))).toBe('categoryId=1&categoryId=2&bookableOnly=true');
  });

  it('초기화는 키워드와 필터를 지우고 정렬은 남긴다', () => {
    const conditions = parse('keyword=a&hostId=3&categoryId=1&bookableOnly=true&sort=price,desc');
    expect(decodeURIComponent(toSearch(resetConditions(conditions)))).toBe('sort=price,desc');
  });
});

describe('고를 수 없게 된 값 빼기 (007 research R10)', () => {
  const conditions = parse('hostId=7&categoryId=1&categoryId=2&sido=26&sido=41&regionCode=11440&regionCode=11680&priceRangeId=3');

  it('목록에 없는 카테고리, 가격 구간, 지역을 뺀다', () => {
    const known = {
      hosts: [],
      categories: [{ id: 2 }],
      priceRanges: [{ id: 4 }],
      regions: [
        { sido: '11', regions: [{ regionCode: '11680' }] },
        { sido: '26', regions: [] },
      ],
    };
    expect(toSearch(dropUnknown(conditions, known))).toBe('categoryId=2&sido=26&regionCode=11680');
    expect(toSearch(dropUnknown(conditions, { ...known, regions: [] }))).toBe('categoryId=2');
  });

  it('아직 받지 못한 목록의 값은 두고, 뺄 것이 없으면 같은 값을 돌려준다', () => {
    expect(dropUnknown(conditions, {})).toBe(conditions);
    expect(dropUnknown(conditions, { hosts: [{ id: 7 }], categories: [{ id: 1 }, { id: 2 }] })).toBe(conditions);
  });
});
