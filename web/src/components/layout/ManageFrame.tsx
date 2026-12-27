'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';

import { useArea } from '@/lib/area/AreaProvider';

/** 왼쪽 메뉴의 묶음. 이름이 없는 묶음의 항목은 묶음 이름과 같은 단계다. 항목은 그 화면을 만드는 spec이 더한다. `count`는 이름 오른쪽 끝의 처리 대기 건수다 */
export type MenuGroup = { label?: string; items: { href: string; label: string; count?: React.ReactNode }[] };

type ManageFrameProps = {
  /** 없으면 메뉴 자리를 두지 않는다 */
  menu?: MenuGroup[];
  /** 상단 바 오른쪽 */
  topRight?: React.ReactNode;
  children: React.ReactNode;
};

/** 호스트 센터와 관리자 콘솔의 뼈대. 데스크톱 전용이라 1280px보다 좁으면 가로로 스크롤한다 (ui-design 5·6장) */
export function ManageFrame({ menu, topRight, children }: ManageFrameProps) {
  const { name, home } = useArea();
  const pathname = usePathname();
  const isCurrent = (href: string) => pathname === href || (href !== home && pathname.startsWith(`${href}/`));
  return (
    <div className="flex min-h-screen min-w-[1280px] flex-col">
      <header className="sticky top-0 z-20 flex h-14 items-center justify-between border-b border-divider bg-background px-6">
        <div className="flex items-center gap-2 text-admin-title">
          <span aria-hidden className="size-6 rounded-admin-control bg-primary-fill" />
          <span>{name}</span>
        </div>
        <div className="flex items-center gap-4">{topRight}</div>
      </header>
      <div className="flex flex-1">
        {menu && (
          <nav aria-label={`${name} 메뉴`} className="w-[220px] shrink-0 border-r border-divider bg-background p-3 pt-4">
            {menu.map((group, index) => (
              <div key={group.label ?? index} className="mb-3">
                {group.label && <p className="flex h-10 items-center px-3 font-bold">{group.label}</p>}
                {group.items.map(({ href, label, count }) => (
                  <Link
                    key={href}
                    href={href}
                    aria-current={isCurrent(href) ? 'page' : undefined}
                    className={`flex h-10 items-center rounded-admin-control pr-3 ${group.label ? 'pl-7' : 'pl-3 font-bold'} aria-[current]:bg-selected aria-[current]:font-bold aria-[current]:text-selected-text`}
                  >
                    {label}
                    {count}
                  </Link>
                ))}
              </div>
            ))}
          </nav>
        )}
        <main className="flex min-w-0 flex-1 flex-col bg-surface px-8 py-6">{children}</main>
      </div>
    </div>
  );
}
