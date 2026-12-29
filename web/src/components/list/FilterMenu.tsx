'use client';

import { ChevronDown } from 'lucide-react';
import { useId, useRef, useState } from 'react';

import { Button } from '@/components/ui/Button';

/** 손님 화면의 필터 칩 모양 (ui-design 8장 "칩과 상태 배지"). 위아래로 누르는 영역을 넓힌다 */
export const filterChipClass = (selected: boolean) =>
  `relative inline-flex h-9 shrink-0 items-center gap-1 rounded-pill border px-3 text-label whitespace-nowrap after:absolute after:inset-x-0 after:-inset-y-1.5 ${
    selected ? 'border-primary-fill bg-selected text-selected-text' : 'border-divider bg-background text-text'
  }`;

/** 관리 화면의 필터 칩 모양 */
export const manageChipClass = (selected: boolean) =>
  `inline-flex h-7 shrink-0 items-center gap-1 rounded-pill border px-3 text-label whitespace-nowrap ${
    selected ? 'border-primary-fill bg-selected text-selected-text' : 'border-divider bg-background text-text'
  }`;

const PANEL_WIDTH = 360;
const MARGIN = 16;

type FilterMenuProps = {
  name: string;
  /** 고른 값의 수. 0이면 고르지 않은 모양이다 */
  count: number;
  /** 안쪽이 칸마다 따로 스크롤하는 높이가 고정된 창 */
  isSplit?: boolean;
  children: React.ReactNode;
};

/** 누르면 고를 값을 보이는 필터 칩. 휴대폰 폭은 화면 아래의 창, 넓은 화면은 칩 아래의 펼침 목록이다 (ui-design 8장) */
export function FilterMenu({ name, count, isSplit = false, children }: FilterMenuProps) {
  const dialog = useRef<HTMLDialogElement>(null);
  const chip = useRef<HTMLButtonElement>(null);
  const titleId = useId();
  const [isOpen, setOpen] = useState(false);
  const [position, setPosition] = useState({ left: 0, top: 0 });

  const open = () => {
    if (chip.current) {
      const { left, bottom } = chip.current.getBoundingClientRect();
      const maxLeft = document.documentElement.clientWidth - PANEL_WIDTH - MARGIN;
      // 값을 고르면 화면이 맨 위로 올라가므로 화면이 아니라 문서에 붙임
      setPosition({ left: Math.max(Math.min(left, maxLeft), 0), top: bottom + window.scrollY + 8 });
    }
    setOpen(true);
    dialog.current?.showModal();
  };

  return (
    <>
      <button ref={chip} type="button" aria-haspopup="dialog" onClick={open} className={filterChipClass(count > 0)}>
        {count > 0 ? `${name} ${count}` : name}
        <ChevronDown aria-hidden className="size-4" />
      </button>
      <dialog
        ref={dialog}
        aria-labelledby={titleId}
        onClose={() => setOpen(false)}
        // 창 안의 빈 곳은 안쪽 상자가 받으므로, 창이 직접 받은 누름은 바깥을 누른 것임
        onClick={(event) => event.target === event.currentTarget && event.currentTarget.close()}
        style={{ '--menu-left': `${position.left}px`, '--menu-top': `${position.top}px` } as React.CSSProperties}
        className="fixed inset-x-0 top-auto bottom-0 m-0 w-full max-w-none rounded-t-card bg-card text-text shadow-floating backdrop:bg-black/40 md:absolute md:inset-x-auto md:top-(--menu-top) md:bottom-auto md:left-(--menu-left) md:w-[360px] md:rounded-card md:border md:border-divider md:backdrop:bg-transparent"
      >
        <div className="flex max-h-[70vh] flex-col pb-[env(safe-area-inset-bottom)] md:max-h-[420px]">
          <div className="flex items-center justify-between border-b border-divider py-1 pr-1 pl-4">
            <h2 id={titleId} className="text-subtitle">
              {name}
            </h2>
            <Button variant="text" onClick={() => dialog.current?.close()}>
              닫기
            </Button>
          </div>
          <div className={isSplit ? 'h-[330px] min-h-0' : 'overflow-y-auto overscroll-contain px-4 py-2'}>
            {isOpen && children}
          </div>
        </div>
      </dialog>
    </>
  );
}
