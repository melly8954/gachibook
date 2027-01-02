'use client';

import { ChevronUp, type LucideIcon } from 'lucide-react';
import Link from 'next/link';
import { useId, useRef } from 'react';

type AccountItem = { label: string; icon: LucideIcon } & (
  | { href: string; onSelect?: undefined }
  | { href?: undefined; onSelect: () => void; disabled?: boolean }
);

type ManageAccountMenuProps = {
  name: string;
  /** 이름 아래의 보조 글. 예: 역할 */
  detail?: string;
  image?: React.ReactNode;
  items: AccountItem[];
};

const ITEM =
  'flex h-9 w-full items-center gap-2.5 rounded-admin-control px-3 text-left hover:bg-surface disabled:text-text-disabled';

/** 관리 화면의 왼쪽 메뉴 맨 아래에 두는 계정 버튼. 누르면 위로 펼쳐진다 (ui-design 6장) */
export function ManageAccountMenu({ name, detail, image, items }: ManageAccountMenuProps) {
  const id = useId();
  const button = useRef<HTMLButtonElement>(null);

  const place = (event: React.ToggleEvent<HTMLDivElement>) => {
    if (event.newState !== 'open' || !button.current) {
      return;
    }
    const { top, left, width } = button.current.getBoundingClientRect();
    const { style } = event.currentTarget;
    style.left = `${left}px`;
    style.width = `${width}px`;
    style.bottom = `${document.documentElement.clientHeight - top + 4}px`;
  };

  return (
    <>
      <button
        ref={button}
        type="button"
        popoverTarget={id}
        aria-label={`${name} 계정 메뉴`}
        className="flex min-h-12 w-full items-center gap-2.5 rounded-admin-control px-2 py-1.5 text-left hover:bg-surface"
      >
        {image}
        <span className="min-w-0 flex-1">
          <span className="block truncate font-bold">{name}</span>
          {detail && <span className="block text-admin-caption text-text-muted">{detail}</span>}
        </span>
        <ChevronUp aria-hidden className="size-4 shrink-0" />
      </button>
      <div
        id={id}
        popover="auto"
        onBeforeToggle={place}
        className="inset-auto rounded-admin-control border border-divider bg-card p-1 text-text shadow-floating"
      >
        {items.map((item) => {
          const { label, icon: Icon } = item;
          const content = (
            <>
              <Icon aria-hidden className="size-4.5 shrink-0" />
              {label}
            </>
          );
          return item.href !== undefined ? (
            <Link
              key={label}
              href={item.href}
              // 같은 뼈대 안에서 옮기면 화면이 바뀌어도 열린 채로 남음
              onClick={(event) => event.currentTarget.closest<HTMLElement>('[popover]')?.hidePopover?.()}
              className={ITEM}
            >
              {content}
            </Link>
          ) : (
            <button
              key={label}
              type="button"
              disabled={item.disabled}
              popoverTarget={id}
              popoverTargetAction="hide"
              onClick={item.onSelect}
              className={ITEM}
            >
              {content}
            </button>
          );
        })}
      </div>
    </>
  );
}
