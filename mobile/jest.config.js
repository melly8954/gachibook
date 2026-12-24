const preset = require('jest-expo/jest-preset');

// 마크다운 해석 라이브러리는 ESM 전용이라 변환 대상에 더함 (003 research R5)
const ESM_PACKAGES =
  'mdast-util-|micromark|unist-util-|decode-named-character-reference|character-entities|ccount|devlop|escape-string-regexp|longest-streak|markdown-table|zwitch';
const [first, ...rest] = preset.transformIgnorePatterns;

module.exports = {
  preset: 'jest-expo',
  // 화면 테스트의 첫 렌더링은 느린 PC에서 기본값 5초를 넘음
  testTimeout: 20_000,
  setupFiles: ['<rootDir>/jest.setup.js'],
  transformIgnorePatterns: [first.replace('(?!', `(?!${ESM_PACKAGES}|`), ...rest],
  // 패키지의 react-native 조건은 ES 모듈이라 Jest가 읽지 못함
  moduleNameMapper: {
    '^lucide-react-native/icons/(.*)$': '<rootDir>/node_modules/lucide-react-native/dist/cjs/icons/$1.js',
  },
};
