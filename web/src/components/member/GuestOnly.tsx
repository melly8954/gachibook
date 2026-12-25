'use client';

import { useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useEffect } from 'react';

import { QueryView } from '@/components/list/QueryView';
import { safeNextPath } from '@/lib/auth/nextPath';
import { useMember } from '@/lib/member/session';

/** 로그인 전에만 여는 화면. 이미 로그인했으면 `next`나 첫 화면으로 보낸다 (004 screens 1장) */
export function GuestOnly({ children }: { children: React.ReactNode }) {
  return (
    <Suspense>
      <Guard>{children}</Guard>
    </Suspense>
  );
}

function Guard({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const next = useSearchParams().get('next');
  const query = useMember();
  // 로그인이 끝나 이 화면으로 왔을 때, 전에 받아 둔 회원 정보를 보고 되돌려 보내지 않게 함
  const loggedIn = query.isFetchedAfterMount && Boolean(query.data);

  useEffect(() => {
    if (loggedIn) {
      router.replace(safeNextPath(next, 'customer'));
    }
  }, [loggedIn, next, router]);

  return <QueryView query={query} fresh>{(member) => (member ? null : children)}</QueryView>;
}
