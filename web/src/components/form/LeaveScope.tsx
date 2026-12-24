'use client';

import { createContext, useContext, useEffect, useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { useArea } from '@/lib/area/AreaProvider';
import { useLeaveGuard } from '@/lib/form/useLeaveGuard';

const LeaveScopeContext = createContext<((dirty: boolean) => void) | null>(null);

/**
 * 양식이 열렸다 닫히는 화면의 이탈 경고 (001 FR-012)
 *
 * 이탈 경고는 방문 기록을 하나 쌓는다. 목록 안 편집처럼 양식을 여러 번 여닫는 화면에서 양식마다 쌓으면 뒤로 가기가
 * 그만큼 막히므로, 이 부품으로 화면을 감싸 경고를 한 번만 둔다.
 */
export function LeaveScope({ children }: { children: React.ReactNode }) {
  const [dirty, setDirty] = useState(false);
  return (
    <LeaveScopeContext value={setDirty}>
      {children}
      <LeaveDialog dirty={dirty} />
    </LeaveScopeContext>
  );
}

/** 양식의 이탈 경고. LeaveScope 안이면 저장하지 않은 입력이 있는지만 알린다 */
export function LeaveWarning({ dirty }: { dirty: boolean }) {
  const report = useContext(LeaveScopeContext);
  useEffect(() => {
    report?.(dirty);
    return () => report?.(false);
  }, [report, dirty]);
  return report ? null : <LeaveDialog dirty={dirty} />;
}

function LeaveDialog({ dirty }: { dirty: boolean }) {
  const { copy } = useArea();
  const guard = useLeaveGuard(dirty);
  return (
    <ConfirmDialog
      open={guard.asking}
      title={copy.leaveTitle}
      confirmLabel="나가기"
      closeLabel="머무르기"
      onConfirm={guard.leave}
      onClose={guard.stay}
    >
      {copy.leaveBody}
    </ConfirmDialog>
  );
}
