import { POLITE_COPY } from '@gachibook/shared';
import { usePreventRemove } from 'expo-router';
import { useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';

type LeaveDialogProps = {
  open: boolean;
  onLeave: () => void;
  onStay: () => void;
};

/** 저장하지 않은 내용을 두고 나갈지 묻는 창 (001 FR-012) */
export const LeaveDialog = ({ open, onLeave, onStay }: LeaveDialogProps) => (
  <ConfirmDialog
    open={open}
    title={POLITE_COPY.leaveTitle}
    body={POLITE_COPY.leaveBody}
    confirmLabel="나가기"
    closeLabel="머무르기"
    onConfirm={onLeave}
    onClose={onStay}
  />
);

/**
 * 뒤로 가기(버튼, 손짓)와 코드의 화면 이동을 막고 나갈지 묻는다 (001 FR-012)
 *
 * 묻지 않고 옮기려면 이동하기 바로 전에 `allowLeave`를 부른다.
 */
export function useLeaveWarning(dirty: boolean) {
  const [leave, setLeave] = useState<(() => void) | null>(null);
  const [leaving, setLeaving] = useState(false);
  const allowLeave = usePreventRemove(dirty && !leaving, ({ repeat }) => setLeave(() => repeat));
  const leaveDialog = (
    <LeaveDialog
      open={leave !== null}
      onLeave={() => {
        setLeave(null);
        setLeaving(true);
        leave?.();
      }}
      onStay={() => setLeave(null)}
    />
  );
  return { allowLeave, leaveDialog };
}
