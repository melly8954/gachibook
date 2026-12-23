import {
  badgeColors,
  categoryBackgrounds,
  colors,
  fontFamily,
  radius,
  shadows,
  typography,
} from '@gachibook/design-tokens';
import type { Config } from 'tailwindcss';
import plugin from 'tailwindcss/plugin';

type Mode = 'light' | 'dark';

const kebab = (name: string) => name.replace(/[A-Z]/g, (letter) => `-${letter.toLowerCase()}`);

function colorValues(mode: Mode): Record<string, string> {
  return Object.fromEntries([
    ...Object.entries(colors[mode]).map(([name, value]) => [kebab(name), value]),
    ...categoryBackgrounds[mode].map((value, index) => [`category-${index + 1}`, value]),
    ...Object.entries(badgeColors[mode]).flatMap(([name, value]) => [
      [`badge-${name}`, value.background],
      [`badge-${name}-text`, value.text],
    ]),
  ]);
}

const cssVariables = (mode: Mode) =>
  Object.fromEntries(Object.entries(colorValues(mode)).map(([name, value]) => [`--gb-${name}`, value]));

const fontSizes = (prefix: string, steps: (typeof typography)['customer' | 'admin']) =>
  Object.fromEntries(
    Object.entries(steps).map(([name, step]): [string, [string, { lineHeight: string; fontWeight: string }]] => [
      `${prefix}${name}`,
      [`${step.size}px`, { lineHeight: `${step.lineHeight}px`, fontWeight: String(step.weight) }],
    ]),
  );

const config: Config = {
  darkMode: ['selector', '[data-theme="dark"]'],
  theme: {
    extend: {
      // 화면마다 dark:를 붙이지 않게, 모드에 따라 값이 바뀌는 CSS 변수로 연결
      colors: Object.fromEntries(Object.keys(colorValues('light')).map((name) => [name, `var(--gb-${name})`])),
      fontFamily: { sans: [fontFamily, 'system-ui', 'sans-serif'] },
      fontSize: { ...fontSizes('', typography.customer), ...fontSizes('admin-', typography.admin) },
      borderRadius: {
        card: `${radius.customer.card}px`,
        control: `${radius.customer.control}px`,
        'admin-card': `${radius.admin.card}px`,
        'admin-control': `${radius.admin.control}px`,
        pill: `${radius.pill}px`,
      },
      boxShadow: shadows,
    },
  },
  plugins: [
    plugin(({ addBase }) => {
      addBase({ ':root': cssVariables('light'), '[data-theme="dark"]': cssVariables('dark') });
    }),
  ],
};

export default config;
