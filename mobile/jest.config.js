module.exports = {
  preset: 'jest-expo',
  // 화면 테스트의 첫 렌더링은 느린 PC에서 기본값 5초를 넘음
  testTimeout: 20_000,
  setupFiles: ['<rootDir>/jest.setup.js'],
  // 패키지의 react-native 조건은 ES 모듈이라 Jest가 읽지 못함
  moduleNameMapper: {
    '^lucide-react-native/icons/(.*)$': '<rootDir>/node_modules/lucide-react-native/dist/cjs/icons/$1.js',
  },
};
