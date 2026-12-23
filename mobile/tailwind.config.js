const {
  badgeColors,
  categoryBackgrounds,
  colors,
  fontFamily,
  radius,
  shadows,
  typography,
} = require('@gachibook/design-tokens');
const plugin = require('tailwindcss/plugin');

const kebab = (name) => name.replace(/[A-Z]/g, (letter) => `-${letter.toLowerCase()}`);

function colorValues(mode) {
  return Object.fromEntries([
    ...Object.entries(colors[mode]).map(([name, value]) => [kebab(name), value]),
    ...categoryBackgrounds[mode].map((value, index) => [`category-${index + 1}`, value]),
    ...Object.entries(badgeColors[mode]).flatMap(([name, value]) => [
      [`badge-${name}`, value.background],
      [`badge-${name}-text`, value.text],
    ]),
  ]);
}

const cssVariables = (mode) =>
  Object.fromEntries(Object.entries(colorValues(mode)).map(([name, value]) => [`--gb-${name}`, value]));

/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ['./src/**/*.{ts,tsx}'],
  presets: [require('nativewind/preset')],
  darkMode: 'class',
  theme: {
    extend: {
      // 화면마다 dark:를 붙이지 않게, 모드에 따라 값이 바뀌는 변수로 연결
      colors: Object.fromEntries(Object.keys(colorValues('light')).map((name) => [name, `var(--gb-${name})`])),
      fontFamily: { sans: [fontFamily] },
      // 앱은 손님 기능만 있어 손님 화면 값만 쓴다 (001 FR-003)
      fontSize: Object.fromEntries(
        Object.entries(typography.customer).map(([name, step]) => [
          name,
          [`${step.size}px`, { lineHeight: `${step.lineHeight}px`, fontWeight: String(step.weight) }],
        ]),
      ),
      borderRadius: {
        card: `${radius.customer.card}px`,
        control: `${radius.customer.control}px`,
        pill: `${radius.pill}px`,
      },
      boxShadow: shadows,
    },
  },
  plugins: [
    plugin(({ addBase }) => {
      addBase({ ':root': cssVariables('light'), '.dark:root': cssVariables('dark') });
    }),
  ],
};
