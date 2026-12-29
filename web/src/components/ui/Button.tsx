'use client';

import { LoaderCircle } from 'lucide-react';
import Link from 'next/link';

import { useArea } from '@/lib/area/AreaProvider';

type Variant = 'primary' | 'secondary' | 'subtle' | 'text' | 'danger' | 'dangerOutline';

const VARIANTS: Record<Variant, string> = {
  primary: 'bg-primary text-on-primary active:bg-primary-pressed',
  secondary: 'border border-input-border bg-background text-text active:bg-surface',
  subtle: 'bg-surface text-text active:bg-divider',
  text: 'text-primary active:bg-surface',
  danger: 'bg-error text-on-primary active:bg-surface active:text-text',
  // 확인 창을 여는 되돌리기 어려운 처리의 버튼. 확인 창 안에서는 danger를 씀
  dangerOutline: 'border border-error bg-background text-error active:bg-surface',
};

function buttonClass(isManage: boolean, variant: Variant, className = '') {
  const size = isManage ? 'h-9 rounded-admin-control px-3.5 text-admin-body' : 'h-12 rounded-control px-5 text-body';
  // 글자 크기 단계가 굵기까지 정하므로 !로 굵게 고정
  return `relative inline-flex shrink-0 items-center justify-center gap-1 whitespace-nowrap font-bold! ${size} ${VARIANTS[variant]} disabled:text-text-disabled ${variant === 'text' ? '' : 'disabled:border-transparent disabled:bg-surface dark:disabled:bg-divider'} ${className}`;
}

type ButtonProps = React.ComponentProps<'button'> & {
  variant?: Variant;
  /** 처리 중. 폭을 그대로 두고 회전 표시를 보이며 누를 수 없다 */
  loading?: boolean;
};

export function Button({ variant = 'secondary', loading = false, className, children, ...props }: ButtonProps) {
  const { isManage } = useArea();
  return (
    <button
      type="button"
      {...props}
      disabled={props.disabled || loading}
      aria-busy={loading || undefined}
      className={buttonClass(isManage, variant, className)}
    >
      <span className={`inline-flex items-center gap-1 ${loading ? 'opacity-0' : ''}`}>{children}</span>
      {loading && <LoaderCircle aria-hidden className="absolute size-5 animate-spin" />}
    </button>
  );
}

type ButtonLinkProps = React.ComponentProps<typeof Link> & {
  variant?: Variant;
  /** 지금은 갈 수 없음. 링크 대신 누를 수 없는 버튼을 보인다 */
  disabled?: boolean;
};

export function ButtonLink({ variant = 'secondary', disabled = false, className, ...props }: ButtonLinkProps) {
  const { isManage } = useArea();
  if (disabled) {
    return (
      <Button variant={variant} className={className} disabled>
        {props.children}
      </Button>
    );
  }
  return <Link {...props} className={buttonClass(isManage, variant, className)} />;
}
