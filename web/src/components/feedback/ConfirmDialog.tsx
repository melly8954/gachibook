'use client';

import { useEffect, useId, useRef } from 'react';

import { Button } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';

type ConfirmDialogProps = {
  open: boolean;
  title: string;
  /** 처리의 대상과 결과 */
  children?: React.ReactNode;
  /** "확인"이 아니라 처리 이름. 예: 예약 취소 */
  confirmLabel: string;
  closeLabel?: string;
  /** 처리 중. 창을 닫거나 다시 누를 수 없다 */
  pending?: boolean;
  onConfirm: () => void;
  onClose: () => void;
};

/** 되돌릴 수 없는 처리 전의 확인 창 (001 FR-010, ui-design 8장) */
export function ConfirmDialog({
  open,
  title,
  children,
  confirmLabel,
  closeLabel = '닫기',
  pending = false,
  onConfirm,
  onClose,
}: ConfirmDialogProps) {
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
      onCancel={(event) => {
        // 창을 여닫는 것은 open 값으로만 함
        event.preventDefault();
        if (!pending) {
          onClose();
        }
      }}
      className={`m-auto w-[calc(100%-32px)] max-w-[400px] bg-card p-6 text-text shadow-floating backdrop:bg-black/40 ${isManage ? 'rounded-admin-card' : 'rounded-card'}`}
    >
      <h2 id={titleId} className={isManage ? 'text-admin-title' : 'text-title'}>
        {title}
      </h2>
      {children && <div className="mt-2 text-text-muted">{children}</div>}
      {/* 열릴 때 초점이 위험 버튼이 아니라 닫기로 가도록 닫기를 먼저 둠 */}
      <div className="mt-5 flex flex-col-reverse gap-2 md:flex-row md:justify-end">
        <Button onClick={onClose} disabled={pending}>
          {closeLabel}
        </Button>
        <Button variant="danger" onClick={onConfirm} loading={pending}>
          {confirmLabel}
        </Button>
      </div>
    </dialog>
  );
}
