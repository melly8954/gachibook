'use client';

import { useEffect, useId, useRef } from 'react';

import { useArea } from '@/lib/area/AreaProvider';

type DialogProps = {
  open: boolean;
  title: string;
  /** 제목 위의 보조 글. 있으면 제목은 소제목 크기다 */
  caption?: string;
  /** Esc를 눌렀을 때 할 일. 없으면 창의 버튼으로만 닫는다 */
  onEscape?: () => void;
  /** 내용 창. 폭이 넓고 바깥을 눌러도 `onEscape`로 닫는다 (ui-design 8장) */
  content?: boolean;
  /** 지도처럼 크게 보일 내용. `content`와 함께 쓴다 */
  large?: boolean;
  children: React.ReactNode;
};

/** 화면 가운데에 뜨는 창의 틀 (ui-design 8장 확인 창) */
export function Dialog({ open, title, caption, onEscape, content = false, large = false, children }: DialogProps) {
  const { isManage } = useArea();
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  const pressedOutside = useRef(false);

  useEffect(() => {
    const dialog = ref.current;
    if (open && !dialog?.open) {
      dialog?.showModal();
    } else if (!open && dialog?.open) {
      dialog.close();
    }
  }, [open]);

  // 바깥(뒤 화면)을 누른 것도 창을 누른 것으로 오므로 자리로 가림
  const isOutside = ({ clientX: x, clientY: y, target, currentTarget }: React.MouseEvent) => {
    const { left, right, top, bottom } = currentTarget.getBoundingClientRect();
    return target === currentTarget && (x < left || x > right || y < top || y > bottom);
  };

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
      // 칸의 글을 끌어 고르다 창 밖에서 놓아도 닫히지 않게, 누르기 시작한 자리도 봄
      onMouseDown={(event) => {
        pressedOutside.current = isOutside(event);
      }}
      onClick={(event) => {
        if (content && pressedOutside.current && isOutside(event)) {
          onEscape?.();
        }
      }}
      className={`m-auto w-[calc(100%-32px)] ${large ? 'max-w-[1000px]' : content ? 'max-w-[440px]' : 'max-w-[400px]'} bg-card p-6 text-text shadow-floating backdrop:bg-black/40 ${isManage ? 'rounded-admin-card' : 'rounded-card'}`}
    >
      {caption && <p className="mb-2 text-caption text-text-muted">{caption}</p>}
      <h2
        id={titleId}
        className={`wrap-anywhere ${isManage ? 'text-admin-title' : caption ? 'text-subtitle' : 'text-title'}`}
      >
        {title}
      </h2>
      {children}
    </dialog>
  );
}
