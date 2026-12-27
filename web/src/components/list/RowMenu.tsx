'use client';

import { Ellipsis } from 'lucide-react';
import { useEffect, useId, useRef } from 'react';

import { Button } from '@/components/ui/Button';

type RowMenuProps = {
  /** 화면 낭독기가 읽는 이름. 행의 이름을 함께 적는다. 예: 도자기 클래스 더 보기 */
  label: string;
  items: { label: string; disabled?: boolean; onSelect: () => void }[];
};

/** 표의 행에서 덜 쓰는 처리를 모아 두는 버튼과 펼침 목록 (ui-design 8장) */
export function RowMenu({ label, items }: RowMenuProps) {
  const id = useId();
  const button = useRef<HTMLSpanElement>(null);
  const list = useRef<HTMLDivElement>(null);

  useEffect(() => {
    // 목록은 화면 기준으로 떠 있어, 스크롤하면 버튼과 떨어지므로 닫음
    const close = () => list.current?.matches(':popover-open') && list.current.hidePopover();
    window.addEventListener('scroll', close, { capture: true, passive: true });
    return () => window.removeEventListener('scroll', close, { capture: true });
  }, []);

  const place = (event: React.ToggleEvent<HTMLDivElement>) => {
    if (event.newState !== 'open' || !button.current) {
      return;
    }
    const { top, bottom, right } = button.current.getBoundingClientRect();
    const { clientWidth, clientHeight } = document.documentElement;
    const { style } = event.currentTarget;
    const height = items.length * 36 + 10;
    style.right = `${clientWidth - right}px`;
    style.top = `${bottom + 4 + height > clientHeight ? top - 4 - height : bottom + 4}px`;
  };

  return (
    <>
      <span ref={button}>
        <Button aria-label={label} popoverTarget={id}>
          <Ellipsis aria-hidden className="size-4" />
        </Button>
      </span>
      {/* 표 상자가 가로로 스크롤되어 잘리므로 화면의 맨 위 층에 띄움 */}
      <div
        ref={list}
        id={id}
        popover="auto"
        onBeforeToggle={place}
        className="inset-auto min-w-28 rounded-admin-control border border-divider bg-card p-1 text-text shadow-floating"
      >
        {items.map((item) => (
          <button
            key={item.label}
            type="button"
            disabled={item.disabled}
            popoverTarget={id}
            popoverTargetAction="hide"
            onClick={item.onSelect}
            className="flex h-9 w-full items-center rounded-admin-control px-3 hover:bg-surface disabled:text-text-disabled"
          >
            {item.label}
          </button>
        ))}
      </div>
    </>
  );
}
