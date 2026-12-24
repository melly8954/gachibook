// 테스트에는 app.config.ts의 값이 들어오지 않음
jest.mock('@/lib/config', () => ({ config: { apiUrl: 'http://localhost:8080', webUrl: 'http://localhost:3000' } }));

jest.mock('@react-native-async-storage/async-storage', () =>
  jest.requireActual('@react-native-async-storage/async-storage/jest/async-storage-mock'),
);
