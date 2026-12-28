'use client';

import { Settings } from 'lucide-react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';

import { NotificationBell } from '@/components/notification/NotificationBell';
import { NotificationStream } from '@/components/notification/NotificationStream';
import { AREAS } from '@/lib/area/area';
import { useMember } from '@/lib/member/session';

import { CustomerFooter } from './CustomerFooter';
import { CUSTOMER_TABS, isInTab, isTabPath, SETTINGS_PATH } from './customerTabs';

/** 손님 웹의 뼈대. 768px부터 상단 메뉴, 그보다 좁으면 하단 탭 (ui-design 5·6장) */
export function CustomerFrame({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const showTabs = isTabPath(pathname);
  const { data: member } = useMember();
  return (
    // 내용이 짧아도 바닥 영역이 화면 맨 아래에 붙게 함
    <div className="md:flex md:min-h-dvh md:flex-col">
      {member && <NotificationStream memberId={member.id} />}
      <header className="sticky top-0 z-20 hidden border-b border-divider bg-background md:block">
        <div className="mx-auto flex h-16 max-w-[1248px] items-stretch gap-8 px-6">
          <Link href="/" className="flex items-center text-title text-primary">
            {AREAS.customer.name}
          </Link>
          <nav aria-label="주 메뉴" className="flex gap-6">
            {CUSTOMER_TABS.map(({ href, label }) => (
              <Link
                key={href}
                href={href}
                aria-current={isInTab(pathname, href) ? 'page' : undefined}
                className="flex items-center border-b-2 border-transparent font-bold text-text-muted aria-[current]:border-primary aria-[current]:text-text"
              >
                {label}
              </Link>
            ))}
          </nav>
          <div className="-mr-3 ml-auto flex items-center text-text-muted">
            <NotificationBell />
            <Link
              href={SETTINGS_PATH}
              aria-label="설정"
              aria-current={pathname === SETTINGS_PATH ? 'page' : undefined}
              className="flex size-12 items-center justify-center aria-[current]:text-primary"
            >
              <Settings aria-hidden className="size-6" />
            </Link>
          </div>
        </div>
      </header>
      <main
        className={`mx-auto max-w-[1248px] px-4 pb-6 md:w-full md:flex-1 md:px-6 md:pt-8 md:pb-12 ${showTabs ? 'max-md:pb-24' : ''}`}
      >
        {children}
      </main>
      <CustomerFooter isHost={member?.host ?? false} />
      {showTabs && (
        <nav
          aria-label="하단 탭"
          className="fixed inset-x-0 bottom-0 z-20 flex border-t border-divider bg-background pb-[env(safe-area-inset-bottom)] md:hidden"
        >
          {CUSTOMER_TABS.map(({ href, label, icon: Icon }) => (
            <Link
              key={href}
              href={href}
              aria-current={pathname === href ? 'page' : undefined}
              className="flex h-16 flex-1 flex-col items-center justify-center gap-1 text-label text-text-muted aria-[current]:text-primary"
            >
              <Icon aria-hidden className="size-6" />
              {label}
            </Link>
          ))}
        </nav>
      )}
    </div>
  );
}
