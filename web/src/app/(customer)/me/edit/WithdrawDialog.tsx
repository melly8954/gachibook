'use client';

import type { components } from '@gachibook/api-types';
import { formatDateTime } from '@gachibook/shared';
import { isBlockedByPublicProgram, WITHDRAW_PHRASE } from '@gachibook/shared/member';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { FormProvider, useForm, useWatch } from 'react-hook-form';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { Dialog } from '@/components/feedback/Dialog';
import { TextField } from '@/components/form/fields';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { PROGRAMS_PATH } from '@/lib/host/programs';

type Schedule = components['schemas']['WithdrawalSchedule'];

const API = '/api/me/withdrawal';

type WithdrawDialogProps = {
  onClose: () => void;
  onWithdrawn: (deletionScheduledAt: string) => Promise<void>;
};

/** 탈퇴 확인 창. 삭제 예정 시각은 서버가 정한 값을 보이고, 정한 문구를 입력해야 탈퇴한다 (004 FR-004, 001 FR-010) */
export function WithdrawDialog({ onClose, onWithdrawn }: WithdrawDialogProps) {
  const showActionError = useActionError();
  const [sending, setSending] = useState(false);
  const [blocked, setBlocked] = useState(false);
  const form = useForm({ defaultValues: { phrase: '' } });
  const agreed = useWatch({ control: form.control, name: 'phrase' }).trim() === WITHDRAW_PHRASE;
  const schedule = useQuery({ queryKey: [API], queryFn: () => apiFetch<Schedule>(API), gcTime: 0 });

  const withdraw = async () => {
    setSending(true);
    try {
      const { deletionScheduledAt } = await apiFetch<Schedule>(API, { method: 'POST' });
      await onWithdrawn(deletionScheduledAt);
    } catch (error) {
      if (isBlockedByPublicProgram(error)) {
        setBlocked(true);
        return;
      }
      // 짧은 안내는 열린 창 뒤에 가려지므로 창을 닫고 알림
      onClose();
      showActionError(error);
    }
  };

  if (blocked) {
    return (
      <Dialog open title="지금은 탈퇴할 수 없어요" onEscape={onClose}>
        <p className="mt-2 text-text-muted">공개 중인 프로그램이 있어요. 먼저 비공개로 바꿔 주세요.</p>
        <div className="mt-5 flex flex-col-reverse gap-2 md:flex-row md:justify-end">
          <Button onClick={onClose}>닫기</Button>
          <ButtonLink href={PROGRAMS_PATH} variant="primary">
            프로그램 목록 보기
          </ButtonLink>
        </div>
      </Dialog>
    );
  }
  return (
    <ConfirmDialog
      open
      title="탈퇴할까요?"
      confirmLabel="회원 탈퇴"
      // 삭제 예정 시각을 보기 전에는 탈퇴할 수 없음
      confirmDisabled={!schedule.data || !agreed}
      pending={sending}
      onConfirm={() => void withdraw()}
      onClose={onClose}
    >
      {schedule.data ? (
        <>
          <p>탈퇴하면 모든 기기에서 로그아웃돼요.</p>
          <p className="mt-2">
            {formatDateTime(schedule.data.deletionScheduledAt)}에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할
            수 있어요.
          </p>
          <div className="mt-4 text-text">
            <FormProvider {...form}>
              <TextField
                name="phrase"
                label={`계속하려면 '${WITHDRAW_PHRASE}'를 입력해 주세요`}
                placeholder={WITHDRAW_PHRASE}
                autoComplete="off"
                readOnly={sending}
              />
            </FormProvider>
          </div>
        </>
      ) : schedule.error && !schedule.isFetching ? (
        <div className="flex flex-col items-start gap-2">
          <p>삭제 예정 시각을 불러오지 못했어요.</p>
          <Button onClick={() => void schedule.refetch()}>다시 시도</Button>
        </div>
      ) : (
        <p>삭제 예정 시각을 확인하고 있어요.</p>
      )}
    </ConfirmDialog>
  );
}
