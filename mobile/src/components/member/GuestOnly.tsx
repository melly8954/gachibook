import { useEffect, useRef, useState } from 'react';

import { Skeleton } from '@/components/list/Skeleton';
import { readTokens } from '@/lib/member/tokenStore';
import { useGoNext } from '@/lib/member/useEnter';

/**
 * 로그인 전에만 여는 화면. 이미 로그인했으면 `next`나 첫 화면으로 보낸다 (004 screens 1장)
 *
 * 열 때 한 번만 확인한다. 이 화면에서 로그인한 뒤의 이동은 화면이 스스로 한다.
 */
export function GuestOnly({ children }: { children: React.ReactNode }) {
  const [isGuest, setIsGuest] = useState(false);
  const goNext = useRef(useGoNext());
  useEffect(() => {
    let closed = false;
    void readTokens().then((tokens) => {
      if (closed) {
        return;
      }
      if (tokens === null) {
        setIsGuest(true);
      } else {
        goNext.current();
      }
    });
    return () => {
      closed = true;
    };
  }, []);
  return isGuest ? children : <Skeleton count={1} />;
}
