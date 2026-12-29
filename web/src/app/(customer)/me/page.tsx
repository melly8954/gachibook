'use client';

import { formatPhone } from '@gachibook/shared';
import { ChevronRight, UserRound } from 'lucide-react';
import Link from 'next/link';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { useLogout } from '@/components/member/LogoutProvider';
import { Button } from '@/components/ui/Button';
import { AREAS } from '@/lib/area/area';
import { useIsWide } from '@/lib/layout/useIsWide';
import type { MyInfo } from '@/lib/member/session';

import { AccountArea } from './edit/Withdrawal';
import { WideAccount } from './WideAccount';

/** C-11 내 정보 (004 FR-001, FR-003, FR-004) */
export default function Page() {
  return (
    // 휴대폰 폭에서는 내용이 짧아도 로그아웃이 하단 탭 바로 위에 오게 함. 96px은 하단 탭이 가리는 자리 (004 C-11)
    <div className="mx-auto max-w-[760px] max-md:flex max-md:min-h-[calc(100dvh-96px)] max-md:flex-col">
      <ScreenHeader title="내 정보" />
      <AccountArea>{(member) => <Account member={member} />}</AccountArea>
    </div>
  );
}

function Account({ member }: { member: MyInfo }) {
  const logout = useLogout();
  if (useIsWide()) {
    return <WideAccount member={member} />;
  }
  return (
    <div className="flex flex-1 flex-col justify-between gap-8">
      <div className="flex flex-col gap-8">
        <ProfileLink member={member} />
        <HostLink host={member.host} />
      </div>
      <Button onClick={logout.ask}>로그아웃</Button>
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
