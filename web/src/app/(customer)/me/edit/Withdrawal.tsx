'use client';

import { formatDateTime } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { createContext, useContext, useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { LeaveScope } from '@/components/form/LeaveScope';
import { MemberOnly } from '@/components/member/MemberOnly';
import { Button } from '@/components/ui/Button';
import { forgetMember, type MyInfo } from '@/lib/member/session';

import { WithdrawDialog } from './WithdrawDialog';

const WithdrawnContext = createContext<(deletionScheduledAt: string) => void>(() => undefined);

/** 회원 정보를 고치고 탈퇴할 수 있는 화면. 탈퇴하면 삭제 예정 시각을 알린 뒤 홈으로 보낸다 (004 FR-004) */
export function AccountArea({ children }: { children: (member: MyInfo) => React.ReactNode }) {
  const router = useRouter();
  const [deletionScheduledAt, setDeletionScheduledAt] = useState<string | null>(null);
  const goHome = () => router.replace('/');
  return (
    <LeaveScope>
      <WithdrawnContext value={setDeletionScheduledAt}>
        <MemberOnly leaving={deletionScheduledAt !== null}>{children}</MemberOnly>
      </WithdrawnContext>
      <Dialog open={deletionScheduledAt !== null} title="탈퇴했어요" onEscape={goHome}>
        <p className="mt-2 text-text-muted">
          {deletionScheduledAt && formatDateTime(deletionScheduledAt)}에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를
          철회할 수 있어요.
        </p>
        <div className="mt-5 flex flex-col md:flex-row md:justify-end">
          <Button onClick={goHome}>닫기</Button>
        </div>
      </Dialog>
    </LeaveScope>
  );
}

/** 확인 창을 여는 탈퇴 버튼. AccountArea 안에서 쓴다 */
export function WithdrawButton({ className }: { className?: string }) {
  const queryClient = useQueryClient();
  const onWithdrawn = useContext(WithdrawnContext);
  const [withdrawing, setWithdrawing] = useState(false);
  return (
    <>
      <Button variant="dangerOutline" className={className} onClick={() => setWithdrawing(true)}>
        회원 탈퇴
      </Button>
      {withdrawing && (
        <WithdrawDialog
          onClose={() => setWithdrawing(false)}
          onWithdrawn={async (deletionScheduledAt) => {
            onWithdrawn(deletionScheduledAt);
            await forgetMember(queryClient);
          }}
        />
      )}
    </>
  );
}
