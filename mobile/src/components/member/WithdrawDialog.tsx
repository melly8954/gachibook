import type { components } from '@gachibook/api-types';
import { formatDateTime } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

type Schedule = components['schemas']['WithdrawalSchedule'];

const API = '/api/me/withdrawal';

type WithdrawDialogProps = {
  onClose: () => void;
  onWithdrawn: (deletionScheduledAt: string) => Promise<void>;
};

/** 탈퇴 확인 창. 삭제 예정 시각은 서버가 정한 값을 보인다 (004 FR-004, 001 FR-010) */
export function WithdrawDialog({ onClose, onWithdrawn }: WithdrawDialogProps) {
  const showActionError = useActionError();
  const [sending, setSending] = useState(false);
  const schedule = useQuery({ queryKey: [API], queryFn: () => apiFetch<Schedule>(API), gcTime: 0 });

  const withdraw = async () => {
    setSending(true);
    try {
      const { deletionScheduledAt } = await apiFetch<Schedule>(API, { method: 'POST' });
      await onWithdrawn(deletionScheduledAt);
    } catch (error) {
      // 짧은 안내는 열린 창 뒤에 가려지므로 창을 닫고 알림
      onClose();
      showActionError(error);
    }
  };

  return (
    <ConfirmDialog
      open
      title="탈퇴할까요?"
      confirmLabel="회원 탈퇴"
      // 삭제 예정 시각을 보기 전에는 탈퇴할 수 없음
      confirmDisabled={!schedule.data}
      pending={sending}
      onConfirm={() => void withdraw()}
      onClose={onClose}
    >
      {schedule.data ? (
        <>
          <AppText tone="muted">탈퇴하면 모든 기기에서 로그아웃돼요.</AppText>
          <AppText tone="muted">
            {`${formatDateTime(schedule.data.deletionScheduledAt)}에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수 있어요.`}
          </AppText>
        </>
      ) : schedule.error && !schedule.isFetching ? (
        <>
          <AppText tone="muted">삭제 예정 시각을 불러오지 못했어요.</AppText>
          <Button onPress={() => void schedule.refetch()}>다시 시도</Button>
        </>
      ) : (
        <AppText tone="muted">삭제 예정 시각을 확인하고 있어요.</AppText>
      )}
    </ConfirmDialog>
  );
}
