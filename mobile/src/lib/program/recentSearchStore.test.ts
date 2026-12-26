import AsyncStorage from '@react-native-async-storage/async-storage';

import { readRecentSearches, saveRecentSearches } from './recentSearchStore';

beforeEach(() => AsyncStorage.clear());
afterEach(() => jest.restoreAllMocks());

it('저장한 검색어를 다시 읽는다', async () => {
  await saveRecentSearches(['도자기', '향수']);
  expect(await readRecentSearches()).toEqual(['도자기', '향수']);
});

it('저장소를 쓸 수 없으면 빈 목록이고, 저장은 조용히 넘어간다', async () => {
  jest.spyOn(AsyncStorage, 'getItem').mockRejectedValue(new Error('막힘'));
  jest.spyOn(AsyncStorage, 'setItem').mockRejectedValue(new Error('막힘'));
  await expect(saveRecentSearches(['도자기'])).resolves.toBeUndefined();
  expect(await readRecentSearches()).toEqual([]);
});
