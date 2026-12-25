// 테스트에는 app.config.ts의 값이 들어오지 않음
jest.mock('@/lib/config', () => ({ config: { apiUrl: 'http://localhost:8080', webUrl: 'http://localhost:3000' } }));

jest.mock('@react-native-async-storage/async-storage', () =>
  jest.requireActual('@react-native-async-storage/async-storage/jest/async-storage-mock'),
);

jest.mock('expo-secure-store', () => {
  const mockItems = new Map();
  return {
    getItemAsync: jest.fn(async (key) => mockItems.get(key) ?? null),
    setItemAsync: jest.fn(async (key, value) => void mockItems.set(key, value)),
    deleteItemAsync: jest.fn(async (key) => void mockItems.delete(key)),
  };
});
