'use client';

import { errorKind } from '@gachibook/shared';
import { QueryClientProvider, type QueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { createContext, useCallback, useContext, useEffect, useState } from 'react';

import { LoginExpiredDialog } from '@/components/feedback/LoginExpiredDialog';
import { AREAS, areaOf } from '@/lib/area/area';
import { loginUrl } from '@/lib/auth/nextPath';

import { createQueryClient } from './queryClient';

/** 지금 로그인한 사람의 정보. 권한 없음(403)을 받으면 다시 읽는다 (002 admin-screens 3장) */
export const LOGIN_QUERY_KEY = ['login'];

const LoginRedirectContext = createContext<(error: unknown) => boolean>(() => false);
const UnsavedInputContext = createContext<Set<symbol> | null>(null);

export function ApiProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const [unsavedInputs] = useState(() => new Set<symbol>());
  const [loginExpired, setLoginExpired] = useState(false);

  // 001 FR-009: 401이면 원래 주소를 담아 그 영역의 로그인 화면으로 이동. 저장하지 않은 입력이 있으면 화면에 남아 안내
  const redirectIfLoggedOut = useCallback(
    (error: unknown) => {
      const { pathname, search } = window.location;
      if (errorKind(error) !== 'login' || pathname === AREAS[areaOf(pathname)].login) {
        return false;
      }
      if (unsavedInputs.size > 0) {
        setLoginExpired(true);
        return true;
      }
      router.replace(loginUrl(pathname + search));
      return true;
    },
    [router, unsavedInputs],
  );
  const [queryClient] = useState(() => {
    const client: QueryClient = createQueryClient((error) => {
      if (!redirectIfLoggedOut(error) && errorKind(error) === 'forbidden') {
        void client.invalidateQueries({ queryKey: LOGIN_QUERY_KEY });
      }
    });
    return client;
  });

  return (
    <LoginRedirectContext value={redirectIfLoggedOut}>
      <UnsavedInputContext value={unsavedInputs}>
        <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
        <LoginExpiredDialog open={loginExpired} onClose={() => setLoginExpired(false)} />
      </UnsavedInputContext>
    </LoginRedirectContext>
  );
}

/** 로그인이 필요한 오류면 로그인 화면으로 보내거나 안내하고 true를 돌려주는 함수. TanStack Query를 거치지 않은 요청에 쓴다 */
export const useLoginRedirect = () => useContext(LoginRedirectContext);

/** 저장하지 않은 입력이 있음을 알린다. 그동안은 로그인이 끝나도 로그인 화면으로 옮기지 않는다 (001 FR-009) */
export function useUnsavedInput(dirty: boolean) {
  const unsavedInputs = useContext(UnsavedInputContext);
  useEffect(() => {
    if (!dirty || !unsavedInputs) {
      return;
    }
    const key = Symbol();
    unsavedInputs.add(key);
    return () => void unsavedInputs.delete(key);
  }, [dirty, unsavedInputs]);
}
