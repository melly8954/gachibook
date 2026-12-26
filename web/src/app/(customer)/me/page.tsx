'use client';

import { formatPhone } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { ChevronRight, UserRound } from 'lucide-react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { useToast } from '@/components/feedback/Toast';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { MemberOnly } from '@/components/member/MemberOnly';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { AREAS } from '@/lib/area/area';
import { forgetMember, type MyInfo } from '@/lib/member/session';

/** C-11 내 정보 (004 FR-001, FR-003) */
export default function Page() {
  const [leaving, setLeaving] = useState(false);
  return (
    // 휴대폰 폭에서는 내용이 짧아도 로그아웃이 하단 탭 바로 위에 오게 함. 96px은 하단 탭이 가리는 자리 (004 C-11)
    <div className="mx-auto max-w-[760px] max-md:flex max-md:min-h-[calc(100dvh-96px)] max-md:flex-col">
      <ScreenHeader title="내 정보" />
      <MemberOnly leaving={leaving}>
        {(member) => (
          <div className="flex flex-col gap-8 max-md:flex-1 max-md:justify-between">
            <div className="flex flex-col gap-8">
              <ProfileLink member={member} />
              <HostLink host={member.host} />
            </div>
            <Logout onLeave={() => setLeaving(true)} />
          </div>
        )}
      </MemberOnly>
    </div>
  );
}

/** 누르면 회원 정보 수정(C-18)으로 가는 줄 */
function ProfileLink({ member }: { member: MyInfo }) {
  return (
    <Link href="/me/edit" className="flex items-center gap-3">
      <span
        aria-hidden
        className="flex size-14 shrink-0 items-center justify-center rounded-pill bg-category-4 text-text"
      >
        <UserRound className="size-6" />
      </span>
      <span className="min-w-0 flex-1">
        <span className="block text-title break-words">{member.name}</span>
        <span className="block text-caption break-all text-text-muted">{member.email}</span>
        <span className="block text-caption text-text-muted">{formatPhone(member.phone)}</span>
      </span>
      <ChevronRight aria-hidden className="size-5 shrink-0 text-text-muted" />
    </Link>
  );
}

/** 호스트이면 호스트 센터, 아니면 입점 신청으로 가는 줄 (005 FR-004) */
function HostLink({ host }: { host: boolean }) {
  return (
    <section>
      <h2 className="text-subtitle">호스트</h2>
      <Link
        href={host ? AREAS.host.home : '/me/host-application'}
        className="flex min-h-14 items-center justify-between gap-3 border-b border-divider"
      >
        {host ? '호스트 센터' : '호스트 입점 신청'}
        <ChevronRight aria-hidden className="size-5 text-text-muted" />
      </Link>
    </section>
  );
}

function Logout({ onLeave }: { onLeave: () => void }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const toast = useToast();
  const showActionError = useActionError();
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);

  const logout = async () => {
    setSending(true);
    try {
      await apiFetch('/api/auth/logout', { method: 'POST' });
      onLeave();
      await forgetMember(queryClient);
      router.replace('/');
      toast.success('로그아웃했어요.');
    } catch (error) {
      // 짧은 안내는 열린 창 뒤에 가려지므로 창을 닫고 알림
      setAsking(false);
      setSending(false);
      showActionError(error);
    }
  };

  return (
    <>
      <Button onClick={() => setAsking(true)}>로그아웃</Button>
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
    </>
  );
}
