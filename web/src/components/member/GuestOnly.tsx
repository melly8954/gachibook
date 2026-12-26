'use client';

import { useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useEffect } from 'react';

import { QueryView } from '@/components/list/QueryView';
import { useMember } from '@/lib/member/session';
import { toCustomer, type Destination } from '@/lib/member/useEnter';

type GuestOnlyProps = {
  /** 이미 로그인한 회원을 보낼 곳. 바뀌지 않는 함수를 넘긴다 */
  destination?: Destination;
  children: React.ReactNode;
};

/** 로그인 전에만 여는 화면. 이미 로그인했으면 `next`나 첫 화면으로 보낸다 (004 screens 1장) */
export function GuestOnly({ destination = toCustomer, children }: GuestOnlyProps) {
  return (
    <Suspense>
      <Guard destination={destination}>{children}</Guard>
    </Suspense>
  );
}

function Guard({ destination, children }: Required<GuestOnlyProps>) {
  const router = useRouter();
  const next = useSearchParams().get('next');
  const query = useMember();
  // 로그인이 끝나 이 화면으로 왔을 때, 전에 받아 둔 회원 정보를 보고 되돌려 보내지 않게 함
  const member = query.isFetchedAfterMount ? query.data : null;

  useEffect(() => {
    if (member) {
      void Promise.resolve(destination(next, async () => member)).then((path) => router.replace(path));
    }
  }, [member, destination, next, router]);

  return <QueryView query={query} fresh>{(loaded) => (loaded ? null : children)}</QueryView>;
}
