import type { components } from '@gachibook/api-types';
import { formatDateTime } from '@gachibook/shared';
import { WITHDRAW_PHRASE, withdrawalBlockers, type WithdrawalBlocker } from '@gachibook/shared/member';
import { useQuery } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { View } from 'react-native';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { TextField } from '@/components/form/fields';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { BOOKINGS_PATH } from '@/lib/booking/bookings';

type Schedule = components['schemas']['WithdrawalSchedule'];

const API = '/api/me/withdrawal';

// 004 FR-004: 탈퇴를 막는 이유. 호스트 센터는 PC 웹에만 있음
const BLOCKERS: Record<WithdrawalBlocker, string> = {
  ACTIVE_BOOKING: '진행 중인 예약이 있어요. 예약을 취소하거나 끝난 뒤에 탈퇴할 수 있어요.',
  HOST_ACTIVE_BOOKING:
    '호스트로 받은 예약이 남아 있어요. PC 웹의 호스트 센터에서 확인하고, 예약이 모두 끝난 뒤에 탈퇴해 주세요.',
  PUBLIC_PROGRAM: '공개 중인 프로그램이 있어요. PC 웹의 호스트 센터에서 먼저 비공개로 바꿔 주세요.',
};

type WithdrawDialogProps = {
  onClose: () => void;
  onWithdrawn: (deletionScheduledAt: string) => Promise<void>;
};

/** 탈퇴 확인 창. 삭제 예정 시각은 서버가 정한 값을 보이고, 정한 문구를 입력해야 탈퇴한다 (004 FR-004, 001 FR-010) */
export function WithdrawDialog({ onClose, onWithdrawn }: WithdrawDialogProps) {
  const router = useRouter();
  const showActionError = useActionError();
  const [sending, setSending] = useState(false);
  const [blocked, setBlocked] = useState<WithdrawalBlocker[]>([]);
  const form = useForm({ defaultValues: { phrase: '' } });
  const agreed = useWatch({ control: form.control, name: 'phrase' }).trim() === WITHDRAW_PHRASE;
  const schedule = useQuery({ queryKey: [API], queryFn: () => apiFetch<Schedule>(API), gcTime: 0 });

  const withdraw = async () => {
    setSending(true);
    try {
      const { deletionScheduledAt } = await apiFetch<Schedule>(API, { method: 'POST' });
      await onWithdrawn(deletionScheduledAt);
    } catch (error) {
      const blockers = withdrawalBlockers(error);
      if (blockers.length > 0) {
        setBlocked(blockers);
        return;
      }
      // 짧은 안내는 열린 창 뒤에 가려지므로 창을 닫고 알림
      onClose();
      showActionError(error);
    }
  };

  if (blocked.length > 0) {
    return (
      <ConfirmDialog open title="지금은 탈퇴할 수 없어요" onClose={onClose}>
        {blocked.map((blocker) => (
          <AppText key={blocker} tone="muted">
            {BLOCKERS[blocker]}
          </AppText>
        ))}
        {blocked.includes('ACTIVE_BOOKING') && (
          <Button
            className="mt-2"
            onPress={() => {
              onClose();
              router.dismissTo(BOOKINGS_PATH);
            }}
          >
            내 예약 보기
          </Button>
        )}
      </ConfirmDialog>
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
          <AppText tone="muted">탈퇴하면 모든 기기에서 로그아웃돼요.</AppText>
          <AppText tone="muted">
            {`${formatDateTime(schedule.data.deletionScheduledAt)}에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수 있어요.`}
          </AppText>
          <View className="mt-2">
            <FormProvider {...form}>
              <TextField
                name="phrase"
                label={`계속하려면 '${WITHDRAW_PHRASE}'를 입력해 주세요`}
                placeholder={WITHDRAW_PHRASE}
                autoCorrect={false}
                autoComplete="off"
                editable={!sending}
              />
            </FormProvider>
          </View>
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
