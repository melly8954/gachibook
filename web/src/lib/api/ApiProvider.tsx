'use client';

import { errorKind } from '@gachibook/shared';
import { QueryClientProvider } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { createContext, useCallback, useContext, useState } from 'react';

import { AREAS, areaOf } from '@/lib/area/area';
import { loginUrl } from '@/lib/auth/nextPath';

import { createQueryClient } from './queryClient';

const LoginRedirectContext = createContext<(error: unknown) => boolean>(() => false);

export function ApiProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();

  // 001 FR-009: 401이면 원래 주소를 담아 그 영역의 로그인 화면으로 이동
  const redirectIfLoggedOut = useCallback(
    (error: unknown) => {
      const { pathname, search } = window.location;
      if (errorKind(error) !== 'login' || pathname === AREAS[areaOf(pathname)].login) {
        return false;
      }
      router.replace(loginUrl(pathname + search));
      return true;
    },
    [router],
  );
  const [queryClient] = useState(() => createQueryClient(redirectIfLoggedOut));

  return (
    <LoginRedirectContext value={redirectIfLoggedOut}>
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    </LoginRedirectContext>
  );
}

/** 로그인이 필요한 오류면 로그인 화면으로 보내고 true를 돌려주는 함수. TanStack Query를 거치지 않은 요청에 쓴다 */
export const useLoginRedirect = () => useContext(LoginRedirectContext);
