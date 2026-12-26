import { parseRecentSearches, RECENT_SEARCHES_KEY } from '@gachibook/shared';

/** 이 브라우저의 최근 검색어. 저장이 막혀 있으면 빈 목록이다 (007 research R11) */
export function readRecentSearches(): string[] {
  try {
    return parseRecentSearches(localStorage.getItem(RECENT_SEARCHES_KEY));
  } catch {
    return [];
  }
}

export function saveRecentSearches(searches: string[]): void {
  try {
    localStorage.setItem(RECENT_SEARCHES_KEY, JSON.stringify(searches));
  } catch {
    // 저장이 막혀도 검색은 그대로 되어야 함
  }
}
