/** 웹과 앱이 최근 검색어를 두는 저장 이름 (007 research R11) */
export const RECENT_SEARCHES_KEY = 'gb_recent_searches';

const MAX_COUNT = 10;

/** 앞뒤 공백을 빼고 이어진 공백을 하나로 줄인 검색어 */
export const normalizeSearch = (keyword: string): string => keyword.trim().replace(/\s+/g, ' ');

/** 검색어를 맨 앞에 넣는다. 이미 있으면 옮기고, 넘치면 오래된 것부터 버린다 (007 FR-004) */
export function addRecentSearch(searches: string[], keyword: string): string[] {
  const added = normalizeSearch(keyword);
  return added ? [added, ...removeRecentSearch(searches, added)].slice(0, MAX_COUNT) : searches;
}

export const removeRecentSearch = (searches: string[], keyword: string): string[] =>
  searches.filter((search) => search !== keyword);

/** 저장된 글을 목록으로 읽는다. 읽을 수 없으면 빈 목록이다 */
export function parseRecentSearches(saved: string | null): string[] {
  try {
    const value: unknown = JSON.parse(saved ?? '[]');
    return Array.isArray(value)
      ? value.filter((search): search is string => typeof search === 'string' && search !== '').slice(0, MAX_COUNT)
      : [];
  } catch {
    return [];
  }
}
