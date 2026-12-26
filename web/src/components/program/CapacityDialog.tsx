'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { FormProvider, useForm } from 'react-hook-form';
import { z } from 'zod';

import { Dialog } from '@/components/feedback/Dialog';
import { TextField } from '@/components/form/fields';
import { Button } from '@/components/ui/Button';
import { useUnsavedInput } from '@/lib/api/ApiProvider';

import { capacityField } from './ScheduleForm';

const schema = z.object({ capacity: capacityField });

type CapacityDialogProps = {
  open: boolean;
  /** 어느 일정인지. 예: 2027-01-13 19:00 */
  scheduleName: string;
  capacity: number;
  /** 처리 중. 창을 닫거나 다시 누를 수 없다 */
  pending: boolean;
  onConfirm: (capacity: number) => void;
  onClose: () => void;
};

/** 일정의 정원만 바꾸는 창 (006 FR-006). 부르는 쪽이 일정마다 `key`를 바꾼다 */
export function CapacityDialog({ open, scheduleName, capacity, pending, onConfirm, onClose }: CapacityDialogProps) {
  // 칸을 벗어날 때 검사하면 오류 문구가 생기며 버튼이 밀려 누르지 못하므로, 처리 버튼을 누를 때 검사
  const form = useForm({ resolver: zodResolver(schema), defaultValues: { capacity: String(capacity) } });
  useUnsavedInput(open && form.formState.isDirty);
  return (
    <Dialog open={open} title="정원 변경" onEscape={() => !pending && onClose()}>
      <FormProvider {...form}>
        <form noValidate onSubmit={(event) => void form.handleSubmit((values) => onConfirm(Number(values.capacity)))(event)}>
          <p className="mt-2 mb-4 text-text-muted">{scheduleName}</p>
          <TextField
            name="capacity"
            label="정원"
            inputMode="numeric"
            required
            action={<span className="shrink-0 self-center text-text-muted">명</span>}
          />
          <div className="mt-5 flex justify-end gap-2">
            <Button onClick={onClose} disabled={pending}>
              닫기
            </Button>
            <Button type="submit" variant="primary" loading={pending}>
              정원 변경
            </Button>
          </div>
        </form>
      </FormProvider>
    </Dialog>
  );
}
