import { describe, expect, it } from 'vitest';

import { addRecentSearch, parseRecentSearches, removeRecentSearch } from './recentSearches';

describe('최근 검색어 (007 FR-004)', () => {
  it('새 검색어를 맨 앞에 넣고, 이미 있으면 맨 앞으로 옮긴다', () => {
    expect(addRecentSearch(['목공', '도자기'], '요리')).toEqual(['요리', '목공', '도자기']);
    expect(addRecentSearch(['목공', '도자기'], '도자기')).toEqual(['도자기', '목공']);
  });

  it('앞뒤 공백을 빼고 이어진 공백을 하나로 줄여 비교한다', () => {
    expect(addRecentSearch(['목공 원데이'], '  목공 \u3000 원데이 ')).toEqual(['목공 원데이']);
    expect(addRecentSearch(['목공'], '   ')).toEqual(['목공']);
  });

  it('10개를 넘으면 오래된 것부터 버린다', () => {
    const ten = Array.from({ length: 10 }, (_, index) => `검색${index}`);
    expect(addRecentSearch(ten, '새것')).toEqual(['새것', ...ten.slice(0, 9)]);
  });

  it('하나만 지운다', () => {
    expect(removeRecentSearch(['목공', '도자기'], '목공')).toEqual(['도자기']);
  });

  it.each([null, '', '{', '"목공"', '{"a":1}', 'null'])('읽을 수 없는 값은 빈 목록이다: %s', (saved) => {
    expect(parseRecentSearches(saved)).toEqual([]);
  });

  it('저장된 목록에서 글이 아닌 것과 넘치는 것을 버린다', () => {
    expect(parseRecentSearches('["목공",1,null,"","도자기"]')).toEqual(['목공', '도자기']);
    expect(parseRecentSearches(JSON.stringify(Array.from({ length: 12 }, (_, index) => `${index}`)))).toHaveLength(10);
  });
});
