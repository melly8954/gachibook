import AsyncStorage from '@react-native-async-storage/async-storage';
import { colorScheme } from 'nativewind';

import { getThemeMode, loadThemeMode, saveThemeMode, THEME_KEY } from './theme';

it('고른 화면 모드를 적용하고 이 기기에 저장한다', async () => {
  const set = jest.spyOn(colorScheme, 'set');
  saveThemeMode('dark');
  expect(getThemeMode()).toBe('dark');
  expect(set).toHaveBeenCalledWith('dark');
  expect(await AsyncStorage.getItem(THEME_KEY)).toBe('dark');
});

it.each([
  ['light', 'light'],
  ['모르는 값', 'system'],
])('저장된 값이 %s이면 %s 모드로 시작한다', async (saved, mode) => {
  await AsyncStorage.setItem(THEME_KEY, saved);
  await loadThemeMode();
  expect(getThemeMode()).toBe(mode);
});

it('저장소를 읽지 못하면 기기 설정을 따른다', async () => {
  jest.spyOn(AsyncStorage, 'getItem').mockRejectedValueOnce(new Error('test'));
  await loadThemeMode();
  expect(getThemeMode()).toBe('system');
});
