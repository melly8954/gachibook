'use client';

import { createContext, useCallback, useContext, useEffect, useId, useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { useArea } from '@/lib/area/AreaProvider';
import { useLeaveGuard } from '@/lib/form/useLeaveGuard';

const LeaveScopeContext = createContext<((form: string, dirty: boolean) => void) | null>(null);
const ReplaceContext = createContext<(url: string) => void>(() => undefined);
const ConfirmLeaveContext = createContext<(go: () => void) => void>((go) => go());

/**
 * LeaveScope 안에서 화면은 그대로 두고 양식만 닫을 때 쓰는 함수
 *
 * 저장하지 않은 입력이 있으면 물은 뒤에, 없으면 바로 넘겨받은 일을 한다.
 */
export const useConfirmLeave = () => useContext(ConfirmLeaveContext);

/** LeaveScope 안에서 저장을 마치고 다른 화면으로 옮기는 함수. 뒤로 가기는 이 화면의 앞 화면으로 간다 */
export const useReplaceAfterSave = () => useContext(ReplaceContext);

/**
 * 양식이 열렸다 닫히는 화면의 이탈 경고 (001 FR-012)
 *
 * 이탈 경고는 방문 기록을 하나 쌓는다. 목록 안 편집처럼 양식을 여러 번 여닫는 화면에서 양식마다 쌓으면 뒤로 가기가
 * 그만큼 막히므로, 이 부품으로 화면을 감싸 경고를 한 번만 둔다.
 */
export function LeaveScope({ children }: { children: React.ReactNode }) {
  // 화면에 양식이 여럿일 수 있어 양식마다 따로 셈
  const [dirtyForms, setDirtyForms] = useState<readonly string[]>([]);
  const report = useCallback((form: string, dirty: boolean) => {
    setDirtyForms((forms) => {
      if (forms.includes(form) === dirty) {
        return forms;
      }
      return dirty ? [...forms, form] : forms.filter((other) => other !== form);
    });
  }, []);
  const guard = useLeaveGuard(dirtyForms.length > 0);
  return (
    <LeaveScopeContext value={report}>
      <ConfirmLeaveContext value={guard.confirm}>
        <ReplaceContext value={guard.replaceWith}>{children}</ReplaceContext>
      </ConfirmLeaveContext>
      <LeaveDialog guard={guard} />
    </LeaveScopeContext>
  );
}

/** 양식의 이탈 경고. LeaveScope 안이면 저장하지 않은 입력이 있는지만 알린다 */
export function LeaveWarning({ dirty }: { dirty: boolean }) {
  const report = useContext(LeaveScopeContext);
  const form = useId();
  useEffect(() => {
    report?.(form, dirty);
    return () => report?.(form, false);
  }, [report, form, dirty]);
  return report ? null : <OwnLeaveWarning dirty={dirty} />;
}

function OwnLeaveWarning({ dirty }: { dirty: boolean }) {
  return <LeaveDialog guard={useLeaveGuard(dirty)} />;
}

function LeaveDialog({ guard }: { guard: ReturnType<typeof useLeaveGuard> }) {
  const { copy } = useArea();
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
