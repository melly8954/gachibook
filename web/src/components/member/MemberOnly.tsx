'use client';

import { useRouter } from 'next/navigation';
import { useEffect } from 'react';

import { QueryView } from '@/components/list/QueryView';
import { loginUrl } from '@/lib/auth/nextPath';
import { useMember, type MyInfo } from '@/lib/member/session';

import { useLogout } from './LogoutProvider';

type MemberOnlyProps = {
  /** 탈퇴로 이 화면을 떠나는 중. 로그인 화면으로 보내지 않는다 */
  leaving?: boolean;
  children: (member: MyInfo) => React.ReactNode;
};

/** 회원만 여는 화면. 로그인하지 않았으면 로그인 화면으로 보낸다 (001 FR-023) */
export function MemberOnly({ leaving: withdrawing = false, children }: MemberOnlyProps) {
  const router = useRouter();
  const query = useMember();
  const loggingOut = useLogout().leaving;
  const leaving = withdrawing || loggingOut;
  // 로그인하고 돌아왔을 때, 전에 읽어 둔 로그인 전 상태를 보고 되돌려 보내지 않게 함
  const needsLogin = !leaving && query.isFetchedAfterMount && query.data === null;

  useEffect(() => {
    if (needsLogin) {
      // 로그인 화면에서 뒤로 가면 그 전에 보던 화면이 나오게 이 화면의 기록을 바꿈
      router.replace(loginUrl(window.location.pathname + window.location.search));
    }
  }, [needsLogin, router]);

  return (
    <QueryView query={query} fresh>
      {(member) => (member && !leaving ? children(member) : null)}
    </QueryView>
  );
}
