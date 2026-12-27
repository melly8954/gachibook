import { estimatedAmount, formatPrice } from '@gachibook/shared';
import { useState } from 'react';
import { View } from 'react-native';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { PeopleStepper } from '@/components/form/PeopleStepper';
import { AppText } from '@/components/ui/AppText';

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
    <ConfirmDialog
      open={open}
      title="인원 줄이기"
      confirmLabel="인원 줄이기"
      confirmVariant="primary"
      pending={pending}
      onConfirm={() => onConfirm(chosen)}
      onClose={onClose}
    >
      <AppText tone="muted">줄인 인원은 다시 늘릴 수 없어요.</AppText>
      <View className="mt-2 gap-4">
        <PeopleStepper
          value={chosen}
          max={max}
          hint={max > 1 ? `1명부터 ${max}명까지` : '1명으로 줄일 수 있어요'}
          disabled={pending}
          onChange={setChosen}
        />
        <View className="flex-row flex-wrap items-baseline justify-between gap-2">
          <AppText tone="muted">바뀔 예상 금액</AppText>
          <AppText accessibilityLiveRegion="polite" bold>
            {formatPrice(estimatedAmount(unitPrice, chosen))}
          </AppText>
        </View>
      </View>
    </ConfirmDialog>
  );
}
