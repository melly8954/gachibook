import type { components } from '@gachibook/api-types';
import { BOOKING_REASON_LABELS } from '@gachibook/shared';
import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { View } from 'react-native';
import { z } from 'zod';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { TextField } from '@/components/form/fields';
import { LeaveDialog } from '@/components/form/LeaveWarning';
import { RadioList } from '@/components/list/OptionList';
import { AppText } from '@/components/ui/AppText';

export type CancelReason = components['schemas']['BookingCancelForm'];

const REASON_MAX_LENGTH = 100;

const schema = z.object({
  reasonCode: z.enum(['', 'SCHEDULE_CHANGE', 'PERSONAL', 'OTHER_PROGRAM', 'OTHER']),
  // 서버와 같이 글자 단위로 셈
  reasonText: z
    .string()
    .trim()
    .refine((text) => [...text].length <= REASON_MAX_LENGTH, `${REASON_MAX_LENGTH}자까지 쓸 수 있어요.`),
});
type Values = z.infer<typeof schema>;

const OPTIONS = Object.entries({ '': '고르지 않음', ...BOOKING_REASON_LABELS.guest }).map(([value, label]) => ({
  value: value as Values['reasonCode'],
  label,
}));

type CancelDialogProps = {
  open: boolean;
  /** 처리 중. 창을 닫거나 다시 누를 수 없다 */
  pending: boolean;
  onConfirm: (reason: CancelReason) => void;
  onClose: () => void;
};

/**
 * 손님의 예약 취소 창. 사유는 고르지 않아도 된다 (008 FR-006, 001 FR-010)
 *
 * 처리에 실패해 창이 닫혀도 다시 열면 쓰던 사유가 남아 있다.
 */
export function CancelDialog({ open, pending, onConfirm, onClose }: CancelDialogProps) {
  const [asking, setAsking] = useState(false);
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { reasonCode: '', reasonText: '' },
  });
  const [code, text] = useWatch({ control: form.control, name: ['reasonCode', 'reasonText'] });
  const isOther = code === 'OTHER';

  const discard = () => {
    setAsking(false);
    form.reset();
    onClose();
  };
  // 001 FR-012: 적던 사유가 있으면 닫기 전에 물음
  const close = () => (isOther && text.trim() !== '' ? setAsking(true) : discard());
  const confirm = form.handleSubmit(({ reasonCode, reasonText }) =>
    onConfirm({
      reasonCode: reasonCode || null,
      reasonText: reasonCode === 'OTHER' ? reasonText || null : null,
    }),
  );

  return (
    <>
      <ConfirmDialog
        // 창 두 개를 겹치지 않고 바꾸어 보임
        open={open && !asking}
        title="예약을 취소할까요?"
        confirmLabel="예약 취소"
        pending={pending}
        onConfirm={() => void confirm()}
        onClose={close}
      >
        <AppText tone="muted">
          취소하면 되돌릴 수 없어요. 같은 일정을 다시 예약하려면 새로 신청해야 해요.
        </AppText>
        <View className="mt-2">
          <AppText bold>취소 사유 (선택)</AppText>
          <AppText variant="caption" tone="muted">
            고른 사유는 호스트에게 보여요.
          </AppText>
          <RadioList
            options={OPTIONS}
            selected={code}
            onChange={(value) => form.setValue('reasonCode', value)}
          />
        </View>
        {isOther && (
          <FormProvider {...form}>
            <TextField
              name="reasonText"
              label="기타 사유 (선택)"
              hint={`${REASON_MAX_LENGTH}자까지 쓸 수 있어요.`}
              editable={!pending}
            />
          </FormProvider>
        )}
      </ConfirmDialog>
      <LeaveDialog open={open && asking} onLeave={discard} onStay={() => setAsking(false)} />
    </>
  );
}
