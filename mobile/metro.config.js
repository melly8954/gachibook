const { getDefaultConfig } = require('expo/metro-config');
const { withNativeWind } = require('nativewind/metro');

module.exports = withNativeWind(getDefaultConfig(__dirname), {
  input: './src/global.css',
  // nativewind의 기본값 14로는 size-12가 42px가 되어 누르는 영역 48px를 지키지 못함 (ui-design 4장)
  inlineRem: 16,
});
