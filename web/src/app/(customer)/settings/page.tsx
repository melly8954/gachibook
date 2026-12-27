import { ChevronRight } from 'lucide-react';
import Link from 'next/link';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { ThemePicker } from '@/components/theme/ThemePicker';

import { NotificationSettings } from './NotificationSettings';

/** C-17 설정 (001 FR-020, 003 FR-002, 009 FR-005, 010 FR-003). 로그인 전에도 연다 */
export default function Page() {
  return (
    <div className="mx-auto max-w-[760px]">
      <ScreenHeader title="설정" />
      <div className="flex flex-col gap-8">
        <section className="flex flex-col gap-2">
          <h2 className="text-subtitle">화면 모드</h2>
          <ThemePicker />
          <p className="text-caption text-text-muted">이 기기에만 적용돼요.</p>
        </section>
        <NotificationSettings />
        <section className="flex flex-col gap-2">
          <h2 className="text-subtitle">안내</h2>
          <div>
            <SettingLink href="/notices">공지사항</SettingLink>
            <SettingLink href="/terms/service">약관 및 개인정보</SettingLink>
          </div>
        </section>
      </div>
    </div>
  );
}

function SettingLink({ href, children }: { href: string; children: React.ReactNode }) {
  return (
    <Link href={href} className="flex min-h-14 items-center justify-between gap-3 border-b border-divider">
      {children}
      <ChevronRight aria-hidden className="size-5 text-text-muted" />
    </Link>
  );
}
