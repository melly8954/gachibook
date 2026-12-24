// 값의 원천은 docs/ui/ui-design.md 2~4장과 8장이다. 문서를 먼저 고치고 여기를 맞춘다

/** 화면 색. 다크는 손님 웹·앱에만 쓴다 */
export const colors = {
  light: {
    primaryFill: '#FF5A3C',
    primary: '#D93A1E',
    primaryPressed: '#B82F16',
    onPrimary: '#FFFFFF',
    accent: '#FFD84D',
    background: '#FFFFFF',
    card: '#FFFFFF',
    surface: '#F6F5F8',
    text: '#1F1D24',
    textMuted: '#6B6776',
    textDisabled: '#A9A5B3',
    divider: '#E4E2E9',
    inputBorder: '#8E8A99',
    error: '#D92D20',
    success: '#1E7A43',
    warning: '#8A5A00',
    info: '#2F5BD3',
    // 선택한 칩과 메뉴 (ui-design 8장 필터 칩)
    selected: '#FFE8E3',
    selectedText: '#A82A14',
  },
  dark: {
    // 다크의 주 색은 배경용과 글자·버튼용을 나누지 않는다
    primaryFill: '#FF7A5F',
    primary: '#FF7A5F',
    primaryPressed: '#FF9A85',
    onPrimary: '#16141C',
    accent: '#FFD84D',
    background: '#16141C',
    card: '#221F2B',
    surface: '#2A2734',
    text: '#F3F1F8',
    textMuted: '#B9B5C6',
    textDisabled: '#6F6A7D',
    divider: '#3A3646',
    inputBorder: '#6E6A7A',
    error: '#FF8A7A',
    success: '#5FD18C',
    warning: '#FFC94D',
    info: '#8AAEFF',
    selected: '#3A2420',
    selectedText: '#FF9A85',
  },
} as const;

/** 카테고리 바탕색. 표시 순서에 따라 돌려 쓴다 */
export const categoryBackgrounds = {
  light: ['#FFE8E3', '#FFF3C4', '#E2F5E8', '#E5EDFF', '#F0E8FF', '#FFE6F0'],
  dark: ['#3A2420', '#3A3220', '#1F3528', '#222D47', '#2E2442', '#3A2230'],
} as const;

/** 상태 배지 색. 어느 상태가 어느 색인지는 ui-design 2장의 예약 상태 색을 따른다 */
export const badgeColors = {
  light: {
    yellow: { background: '#FFF3C4', text: '#7A5200' },
    green: { background: '#E2F5E8', text: '#1E7A43' },
    blue: { background: '#E5EDFF', text: '#2F5BD3' },
    gray: { background: '#EEEDF1', text: '#5E5A69' },
  },
  dark: {
    yellow: { background: '#3A3220', text: '#FFD56B' },
    green: { background: '#1F3528', text: '#7BE0A2' },
    blue: { background: '#222D47', text: '#9DB9FF' },
    gray: { background: '#2E2B37', text: '#C4C0D0' },
  },
} as const;

export const fontFamily = 'Pretendard';

/** 굵기는 보통과 굵게 두 가지만 쓴다 */
export const fontWeight = { regular: 400, bold: 700 } as const;

/** 글자 크기 단계. 단위는 px */
export const typography = {
  customer: {
    display: { size: 24, lineHeight: 32, weight: fontWeight.bold },
    title: { size: 20, lineHeight: 28, weight: fontWeight.bold },
    subtitle: { size: 17, lineHeight: 24, weight: fontWeight.bold },
    body: { size: 15, lineHeight: 22, weight: fontWeight.regular },
    caption: { size: 13, lineHeight: 18, weight: fontWeight.regular },
    label: { size: 12, lineHeight: 16, weight: fontWeight.bold },
  },
  admin: {
    display: { size: 20, lineHeight: 28, weight: fontWeight.bold },
    title: { size: 16, lineHeight: 24, weight: fontWeight.bold },
    subtitle: { size: 14, lineHeight: 20, weight: fontWeight.bold },
    body: { size: 14, lineHeight: 20, weight: fontWeight.regular },
    caption: { size: 12, lineHeight: 16, weight: fontWeight.regular },
    label: { size: 12, lineHeight: 16, weight: fontWeight.bold },
  },
} as const;

/** 모서리. 단위는 px */
export const radius = {
  customer: { card: 18, control: 12 },
  admin: { card: 8, control: 8 },
  pill: 9999,
} as const;

/** 간격과 크기. 단위는 px */
export const spacingUnit = 4;
export const minTouchSize = 48;
export const iconSize = { customer: 24, customerInline: 20, admin: 20 } as const;

/** 그림자. 관리 화면의 카드와 다크에는 카드 그림자를 쓰지 않는다 */
export const shadows = {
  card: '0 2px 8px rgba(0,0,0,0.06)',
  floating: '0 8px 24px rgba(0,0,0,0.12)',
} as const;
