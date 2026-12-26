'use client';

import type { LucideIcon } from 'lucide-react';
import { useRouter } from 'next/navigation';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { Button, ButtonLink } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';

type ErrorPanelProps = {
  icon: LucideIcon;
  title: string;
  body: string;
  /** 없으면 이전 화면 버튼을 보인다 */
  onRetry?: () => void;
  /** 이 화면에서 할 수 있는 다른 일 */
  link?: { href: string; label: string };
};

/** 오류 화면 E-01~E-03의 공통 모양 (001 web-routes 3장) */
export function ErrorPanel({ icon: Icon, title, body, onRetry, link }: ErrorPanelProps) {
  const { isManage, home, homeLabel } = useArea();
  const router = useRouter();
  const goBack = () => (window.history.length > 1 ? router.back() : router.push(home));

  const homeLink = (
    <ButtonLink href={home} variant={onRetry ? 'secondary' : 'primary'}>
      {homeLabel}
    </ButtonLink>
  );
  const retryButton = (
    <Button variant="primary" onClick={onRetry}>
      다시 시도
    </Button>
  );
  const primary = onRetry ? retryButton : homeLink;
  const secondary = onRetry ? homeLink : <Button onClick={goBack}>이전 화면</Button>;

  const extraLink = link && <ButtonLink href={link.href}>{link.label}</ButtonLink>;

  if (isManage) {
    return (
      <section className="flex flex-col items-center gap-3 rounded-admin-card border border-divider bg-card px-6 py-16 text-center">
        <Icon aria-hidden className="size-12 text-text-muted" />
        <h1 className="text-admin-title">{title}</h1>
        <p className="text-text-muted">{body}</p>
        <div className="mt-2 flex gap-2">
          {secondary}
          {extraLink}
          {primary}
        </div>
      </section>
    );
  }
  return (
    <>
      <ScreenHeader />
      <section className="mx-auto flex max-w-[280px] flex-col items-stretch gap-2 pt-40 text-center">
        <Icon aria-hidden className="mx-auto size-12 text-text-muted" />
        <h1 className="text-display">{title}</h1>
        <p className="mb-2 text-text-muted">{body}</p>
        {primary}
        {extraLink}
        {secondary}
      </section>
    </>
  );
}
