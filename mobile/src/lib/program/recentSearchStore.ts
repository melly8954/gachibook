import { parseRecentSearches, RECENT_SEARCHES_KEY } from '@gachibook/shared';
import AsyncStorage from '@react-native-async-storage/async-storage';

/** 이 기기의 최근 검색어. 저장소를 쓸 수 없으면 빈 목록이다 (007 research R11) */
export const readRecentSearches = (): Promise<string[]> =>
  AsyncStorage.getItem(RECENT_SEARCHES_KEY).then(parseRecentSearches, () => []);

// 저장하지 못해도 검색은 그대로 되어야 함
export const saveRecentSearches = (searches: string[]): Promise<void> =>
  AsyncStorage.setItem(RECENT_SEARCHES_KEY, JSON.stringify(searches)).catch(() => undefined);
