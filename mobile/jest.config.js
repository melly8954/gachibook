const preset = require('jest-expo/jest-preset');

// 마크다운 해석 라이브러리는 ESM 전용이라 변환 대상에 더함 (003 research R5)
const ESM_PACKAGES =
  'mdast-util-|micromark|unist-util-|decode-named-character-reference|character-entities|ccount|devlop|escape-string-regexp|longest-streak|markdown-table|zwitch';
const [first, ...rest] = preset.transformIgnorePatterns;

module.exports = {
  preset: 'jest-expo',
  transformIgnorePatterns: [first.replace('(?!', `(?!${ESM_PACKAGES}|`), ...rest],
};
