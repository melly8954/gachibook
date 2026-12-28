'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { useMemo } from 'react';
import { FormProvider, useForm } from 'react-hook-form';
import { z } from 'zod';

import { TextAreaField } from '@/components/form/fields';
import { LeaveWarning, useConfirmLeave } from '@/components/form/LeaveScope';
import { Button } from '@/components/ui/Button';
import { useUnsavedInput } from '@/lib/api/ApiProvider';
import { useArea } from '@/lib/area/AreaProvider';

import { Dialog } from './Dialog';

const REASON_MAX_LENGTH = 500;

type ReasonDialogProps = {
  open: boolean;
  title: string;
  /** 처리의 대상과 결과 */
  children: React.ReactNode;
  /** 사유 칸의 이름. 예: 반려 사유 */
  reasonLabel: string;
  /** 사유 칸 아래에 덧붙일 안내 */
  reasonNotice?: string;
  /** 처리 이름. 예: 반려 */
  confirmLabel: string;
  /** 처리 중. 창을 닫거나 다시 누를 수 없다 */
  pending: boolean;
  /** 사유를 적다가 닫거나 화면을 떠나면 묻고, 닫으면 사유를 비운다. LeaveScope 안에서 쓴다 (001 FR-012) */
  warnOnLeave?: boolean;
  onConfirm: (reason: string) => void;
  onClose: () => void;
};

/**
 * 사유를 받는 확인 창 (005 FR-002, FR-003, 006 FR-007, 001 FR-010)
 *
 * 처리에 실패해 창이 닫혀도 다시 열면 쓰던 사유가 남아 있다. 처리한 뒤에는 부르는 쪽이 `key`를 바꿔 비운다.
 */
export function ReasonDialog({
  open,
  title,
  children,
  reasonLabel,
  reasonNotice,
  confirmLabel,
  pending,
  warnOnLeave = false,
  onConfirm,
  onClose,
}: ReasonDialogProps) {
  const { copy } = useArea();
  const schema = useMemo(() => {
    const message = copy.reasonLength(reasonLabel, REASON_MAX_LENGTH);
    // 서버와 같이 글자 단위로 셈
    const fits = (reason: string) => reason.length > 0 && [...reason].length <= REASON_MAX_LENGTH;
    return z.object({ reason: z.string().trim().refine(fits, message) });
  }, [reasonLabel, copy]);
  // 칸을 벗어날 때 검사하면 오류 문구가 생기며 버튼이 밀려 누르지 못하므로, 처리 버튼을 누를 때 검사
  const form = useForm({ resolver: zodResolver(schema), defaultValues: { reason: '' } });
  const { isDirty } = form.formState;
  useUnsavedInput(isDirty);
  const confirmLeave = useConfirmLeave();
  const close = () => {
    if (!warnOnLeave) {
      onClose();
      return;
    }
    confirmLeave(() => {
      form.reset();
      onClose();
    });
  };

  return (
    <Dialog open={open} title={title} onEscape={() => !pending && close()}>
      {warnOnLeave && <LeaveWarning dirty={open && isDirty} />}
      <FormProvider {...form}>
        <form noValidate onSubmit={(event) => void form.handleSubmit(({ reason }) => onConfirm(reason))(event)}>
          <div className="mt-2 mb-4 text-text-muted">{children}</div>
          <TextAreaField
            name="reason"
            label={reasonLabel}
            required
            hint={[copy.reasonHint(REASON_MAX_LENGTH), reasonNotice].filter(Boolean).join(' ')}
          />
          <div className="mt-5 flex justify-end gap-2">
            <Button onClick={close} disabled={pending}>
              닫기
            </Button>
            <Button type="submit" variant="danger" loading={pending}>
              {confirmLabel}
            </Button>
          </div>
        </form>
      </FormProvider>
    </Dialog>
  );
}
