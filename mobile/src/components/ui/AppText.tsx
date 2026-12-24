import { Text, type TextProps } from 'react-native';

const VARIANTS = {
  display: 'text-display',
  title: 'text-title',
  subtitle: 'text-subtitle',
  body: 'text-body',
  caption: 'text-caption',
  label: 'text-label',
};

const TONES = {
  default: 'text-text',
  muted: 'text-text-muted',
  disabled: 'text-text-disabled',
  primary: 'text-primary',
  onPrimary: 'text-on-primary',
  selected: 'text-selected-text',
  error: 'text-error',
  warning: 'text-badge-yellow-text',
};

export type TextTone = keyof typeof TONES;

type AppTextProps = TextProps & { variant?: keyof typeof VARIANTS; tone?: TextTone; bold?: boolean };

/** 앱의 모든 글자. 앱은 글꼴과 색을 부모에게서 물려받지 않아 여기서 정한다 (ui-design 3장) */
export function AppText({ variant = 'body', tone = 'default', bold = false, className = '', ...props }: AppTextProps) {
  return (
    <Text {...props} className={`${VARIANTS[variant]} ${TONES[tone]} ${bold ? 'font-bold' : ''} ${className}`} />
  );
}
