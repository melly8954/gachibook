'use client';

import { useEffect, useId, useRef } from 'react';

import { useArea } from '@/lib/area/AreaProvider';

type DialogProps = {
  open: boolean;
  title: string;
  /** Esc를 눌렀을 때 할 일. 없으면 창의 버튼으로만 닫는다 */
  onEscape?: () => void;
  children: React.ReactNode;
};

/** 화면 가운데에 뜨는 창의 틀 (ui-design 8장 확인 창) */
export function Dialog({ open, title, onEscape, children }: DialogProps) {
  const { isManage } = useArea();
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (open && !dialog?.open) {
      dialog?.showModal();
    } else if (!open && dialog?.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onKeyDown={(event) => {
        // 크롬은 cancel을 두 번 잇달아 막으면 그냥 닫으므로 키에서 막음
        if (event.key === 'Escape') {
          event.preventDefault();
          onEscape?.();
        }
      }}
      onCancel={(event) => {
        // 창을 여닫는 것은 open 값으로만 함
        event.preventDefault();
        onEscape?.();
      }}
      className={`m-auto w-[calc(100%-32px)] max-w-[400px] bg-card p-6 text-text shadow-floating backdrop:bg-black/40 ${isManage ? 'rounded-admin-card' : 'rounded-card'}`}
    >
      <h2 id={titleId} className={isManage ? 'text-admin-title' : 'text-title'}>
        {title}
      </h2>
      {children}
    </dialog>
  );
}
