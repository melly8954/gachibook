'use client';

import { estimatedAmount, formatPrice } from '@gachibook/shared';
import { useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { PeopleStepper } from '@/components/form/PeopleStepper';
import { Button } from '@/components/ui/Button';

type ReducePeopleDialogProps = {
  open: boolean;
  /** 지금 인원 */
  people: number;
  /** 신청 당시 1인당 가격 */
  unitPrice: number;
  /** 처리 중. 창을 닫거나 다시 누를 수 없다 */
  pending: boolean;
  onConfirm: (people: number) => void;
  onClose: () => void;
};

/** 인원 줄이기 창. 바뀔 금액과 다시 늘릴 수 없음을 알린다 (008 FR-015) */
export function ReducePeopleDialog({ open, people, unitPrice, pending, onConfirm, onClose }: ReducePeopleDialogProps) {
  const max = people - 1;
  const [chosen, setChosen] = useState(max);
  return (
    <Dialog open={open} title="인원 줄이기" onEscape={() => !pending && onClose()}>
      <p className="mt-2 mb-4 text-text-muted">줄인 인원은 다시 늘릴 수 없어요.</p>
      <PeopleStepper
        value={chosen}
        max={max}
        hint={max > 1 ? `1명부터 ${max}명까지` : '1명으로 줄일 수 있어요'}
        disabled={pending}
        onChange={setChosen}
      />
      <div className="mt-4 flex items-baseline justify-between gap-2 tabular-nums">
        <span className="text-text-muted">바뀔 예상 금액</span>
        <strong aria-live="polite">{formatPrice(estimatedAmount(unitPrice, chosen))}</strong>
      </div>
      <div className="mt-5 flex flex-col-reverse gap-2 md:flex-row md:justify-end">
        <Button onClick={onClose} disabled={pending}>
          닫기
        </Button>
        <Button variant="primary" onClick={() => onConfirm(chosen)} loading={pending}>
          인원 줄이기
        </Button>
      </div>
    </Dialog>
  );
}
