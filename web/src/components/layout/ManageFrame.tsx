'use client';

import { ChevronDown, ChevronUp, type LucideIcon } from 'lucide-react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { useId, useState } from 'react';

import { useArea } from '@/lib/area/AreaProvider';

type MenuItem = {
  href: string;
  label: string;
  icon: LucideIcon;
  /** 이름 오른쪽 끝의 건수 */
  count?: React.ReactNode;
};

/** 왼쪽 메뉴의 묶음. 이름이 없으면 접지 않고 묶음 이름과 같은 단계로 보인다. 항목은 그 화면을 만드는 spec이 더한다 */
export type MenuGroup = { items: MenuItem[] } & (
  | { label?: undefined }
  | {
      label: string;
      icon: LucideIcon;
      /** 닫혔을 때 이름 옆에 보일, 항목들의 처리 대기 건수의 합 */
      count?: React.ReactNode;
    }
);

type ManageFrameProps = {
  /** 없으면 메뉴 자리를 두지 않는다 */
  menu?: MenuGroup[];
  /** 메뉴 맨 아래에 고정하는 계정 버튼 */
  account?: React.ReactNode;
  /** 상단 바 오른쪽. 메뉴가 없는 화면에만 쓴다 */
  topRight?: React.ReactNode;
  children: React.ReactNode;
};

/** 호스트 센터와 관리자 콘솔의 뼈대. 데스크톱 전용이라 1280px보다 좁으면 가로로 스크롤한다 (ui-design 5·6장) */
export function ManageFrame({ menu, account, topRight, children }: ManageFrameProps) {
  const { name } = useArea();
  return (
    <div className="flex min-h-screen min-w-[1280px] flex-col">
      <header className="sticky top-0 z-20 flex h-14 items-center justify-between border-b border-divider bg-background px-6">
        <div className="flex items-center gap-2 text-admin-title">
          <span aria-hidden className="size-6 rounded-admin-control bg-primary-fill" />
          <span>{name}</span>
        </div>
        {topRight}
      </header>
      <div className="flex flex-1">
        {menu && (
          <div className="w-[220px] shrink-0 border-r border-divider bg-background">
            {/* 본문이 길어도 계정 버튼이 화면 아래에 남게 메뉴를 화면 높이로 고정 */}
            <div className="sticky top-14 flex h-[calc(100vh-3.5rem)] flex-col">
              <SideMenu menu={menu} />
              {account && <div className="border-t border-divider p-3">{account}</div>}
            </div>
          </div>
        )}
        <main className="flex min-w-0 flex-1 flex-col bg-surface px-8 py-6">{children}</main>
      </div>
    </div>
  );
}

const ITEM = 'flex h-10 w-full items-center gap-2.5 rounded-admin-control pr-3';

function SideMenu({ menu }: { menu: MenuGroup[] }) {
  const { name, home } = useArea();
  const pathname = usePathname();
  const id = useId();
  const isUnder = (path: string, href: string) => path === href || (href !== home && path.startsWith(`${href}/`));
  const hasPath = ({ items }: MenuGroup, path: string) => items.some(({ href }) => isUnder(path, href));

  const labels = menu.flatMap(({ label }) => label ?? []);
  // 주소로 바로 연 화면이 묶음 안에 있으면 그 묶음만 열고 시작함. 메뉴는 로그인을 확인한 뒤에 와서 첫 주소를 기억해 둠
  const [firstPath] = useState(pathname);
  const [chosen, setChosen] = useState<string[] | null>(null);
  const opened = chosen ?? menu.flatMap((group) => (group.label && hasPath(group, firstPath) ? group.label : []));
  const toggle = (label: string) =>
    setChosen(opened.includes(label) ? opened.filter((other) => other !== label) : [...opened, label]);

  const link = ({ href, label, icon: Icon, count }: MenuItem, className: string) => (
    <Link
      key={href}
      href={href}
      aria-current={isUnder(pathname, href) ? 'page' : undefined}
      className={`${ITEM} ${className} aria-[current]:bg-selected aria-[current]:font-bold aria-[current]:text-selected-text`}
    >
      <Icon aria-hidden className="size-4.5 shrink-0" />
      {label}
      {count}
    </Link>
  );

  return (
    <nav aria-label={`${name} 메뉴`} className="min-h-0 flex-1 overflow-y-auto p-3 pt-4">
      {menu.map((group) => {
        if (!group.label) {
          return group.items.map((item) => link(item, 'pl-3 font-bold'));
        }
        const { label, icon: Icon, count, items } = group;
        const open = opened.includes(label);
        const Chevron = open ? ChevronUp : ChevronDown;
        return (
          <div key={label}>
            <button
              type="button"
              aria-expanded={open}
              aria-controls={`${id}-${label}`}
              onClick={() => toggle(label)}
              className={`${ITEM} pl-3 font-bold hover:bg-surface ${!open && hasPath(group, pathname) ? 'text-selected-text' : ''}`}
            >
              <Icon aria-hidden className="size-4.5 shrink-0" />
              {label}
              <span className="ml-auto flex items-center gap-2">
                {!open && count}
                <Chevron aria-hidden className="size-4 shrink-0" />
              </span>
            </button>
            <div id={`${id}-${label}`} hidden={!open}>
              {/* 아이콘을 묶음 이름의 글자 자리에 맞춤 */}
              {open && items.map((item) => link(item, 'pl-10'))}
            </div>
          </div>
        );
      })}
      {labels.length > 0 && (
        <button
          type="button"
          onClick={() => setChosen(opened.length > 0 ? [] : labels)}
          className={`${ITEM} mt-2 pl-3 text-text-muted hover:bg-surface`}
        >
          {opened.length > 0 ? '전체 닫기' : '전체 열기'}
        </button>
      )}
    </nav>
  );
}
