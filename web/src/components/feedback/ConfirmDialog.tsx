'use client';

import { Button } from '@/components/ui/Button';

import { Dialog } from './Dialog';

type ConfirmDialogProps = {
  open: boolean;
  title: string;
  /** 처리의 대상과 결과 */
  children?: React.ReactNode;
  /** "확인"이 아니라 처리 이름. 예: 예약 취소 */
  confirmLabel: string;
  /** 잃는 것이 없는 처리면 primary */
  confirmVariant?: 'danger' | 'primary';
  closeLabel?: string;
  /** 처리 중. 창을 닫거나 다시 누를 수 없다 */
  pending?: boolean;
  /** 결과를 아직 알리지 못해 처리할 수 없음 */
  confirmDisabled?: boolean;
  onConfirm: () => void;
  onClose: () => void;
};

/** 되돌릴 수 없는 처리 전의 확인 창 (001 FR-010, ui-design 8장) */
export function ConfirmDialog({
  open,
  title,
  children,
  confirmLabel,
  confirmVariant = 'danger',
  closeLabel = '닫기',
  pending = false,
  confirmDisabled = false,
  onConfirm,
  onClose,
}: ConfirmDialogProps) {
  return (
    <Dialog open={open} title={title} onEscape={() => !pending && onClose()}>
      {children && <div className="mt-2 text-text-muted">{children}</div>}
      {/* 열릴 때 초점이 위험 버튼이 아니라 닫기로 가도록 닫기를 먼저 둠 */}
      <div className="mt-5 flex flex-col-reverse gap-2 md:flex-row md:justify-end">
        <Button onClick={onClose} disabled={pending}>
          {closeLabel}
        </Button>
        <Button variant={confirmVariant} onClick={onConfirm} disabled={confirmDisabled} loading={pending}>
          {confirmLabel}
        </Button>
      </div>
    </Dialog>
  );
}
