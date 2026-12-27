'use client';

import type { components } from '@gachibook/api-types';
import { BOOKING_REASON_LABELS } from '@gachibook/shared';
import { zodResolver } from '@hookform/resolvers/zod';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { Dialog } from '@/components/feedback/Dialog';
import { SelectField, TextField } from '@/components/form/fields';
import { LeaveWarning, useConfirmLeave } from '@/components/form/LeaveScope';
import { Button } from '@/components/ui/Button';
import { toOptions } from '@/lib/list/toOptions';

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
  const confirmLeave = useConfirmLeave();
  const form = useForm<z.infer<typeof schema>>({
    resolver: zodResolver(schema),
    defaultValues: { reasonCode: '', reasonText: '' },
  });
  const [code, text] = useWatch({ control: form.control, name: ['reasonCode', 'reasonText'] });
  const isOther = code === 'OTHER';
  const close = () =>
    confirmLeave(() => {
      form.reset();
      onClose();
    });

  return (
    <Dialog open={open} title="예약을 취소할까요?" onEscape={() => !pending && close()}>
      <LeaveWarning dirty={open && isOther && text.trim() !== ''} />
      <FormProvider {...form}>
        <form
          noValidate
          onSubmit={(event) =>
            void form.handleSubmit(({ reasonCode, reasonText }) =>
              onConfirm({
                reasonCode: reasonCode || null,
                reasonText: reasonCode === 'OTHER' ? reasonText || null : null,
              }),
            )(event)
          }
        >
          <p className="mt-2 mb-4 text-text-muted">
            취소하면 되돌릴 수 없어요. 같은 일정을 다시 예약하려면 새로 신청해야 해요.
          </p>
          <div className="flex flex-col gap-4">
            <SelectField name="reasonCode" label="취소 사유 (선택)" hint="고른 사유는 호스트에게 보여요.">
              <option value="">고르지 않음</option>
              {toOptions(BOOKING_REASON_LABELS.guest).map(({ value, label }) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </SelectField>
            {isOther && (
              <TextField name="reasonText" label="기타 사유 (선택)" hint={`${REASON_MAX_LENGTH}자까지 쓸 수 있어요.`} />
            )}
          </div>
          <div className="mt-5 flex flex-col-reverse gap-2 md:flex-row md:justify-end">
            <Button onClick={close} disabled={pending}>
              닫기
            </Button>
            <Button type="submit" variant="danger" loading={pending}>
              예약 취소
            </Button>
          </div>
        </form>
      </FormProvider>
    </Dialog>
  );
}
