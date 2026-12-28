'use client';

import { useQueryClient } from '@tanstack/react-query';
import { usePathname, useRouter } from 'next/navigation';
import { createContext, useContext, useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { useToast } from '@/components/feedback/Toast';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { AREAS } from '@/lib/area/area';
import { forgetMember } from '@/lib/member/session';

const LogoutContext = createContext({
  /** 로그아웃을 마치고 화면을 떠나는 중 */
  leaving: false,
  ask: () => {},
});

export const useLogout = () => useContext(LogoutContext);

/** 로그아웃 확인과 처리. 상단 메뉴와 내 정보가 함께 쓴다 (004 FR-001) */
export function LogoutProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const queryClient = useQueryClient();
  const toast = useToast();
  const showActionError = useActionError();
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);
  /** 로그아웃한 화면. 다른 화면으로 옮기면 비운다 */
  const [leftFrom, setLeftFrom] = useState<string | null>(null);
  if (leftFrom !== null && leftFrom !== pathname) {
    setLeftFrom(null);
  }

  const logout = async () => {
    setSending(true);
    try {
      await apiFetch('/api/auth/logout', { method: 'POST' });
      setLeftFrom(pathname);
      await forgetMember(queryClient);
      router.replace(AREAS.customer.home);
      toast.success('로그아웃했어요.');
    } catch (error) {
      showActionError(error);
    } finally {
      // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
      setAsking(false);
      setSending(false);
    }
  };

  return (
    <LogoutContext value={{ leaving: leftFrom !== null, ask: () => setAsking(true) }}>
      {children}
      <ConfirmDialog
        open={asking}
        title="로그아웃할까요?"
        confirmLabel="로그아웃"
        confirmVariant="primary"
        pending={sending}
        onConfirm={() => void logout()}
        onClose={() => setAsking(false)}
      >
        다시 쓰려면 로그인해야 해요.
      </ConfirmDialog>
    </LogoutContext>
  );
}
