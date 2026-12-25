import { errorKind } from '@gachibook/shared';
import { QueryClientProvider } from '@tanstack/react-query';
import { useRouter, useUnstableGlobalHref } from 'expo-router';
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';

import { LOGIN_PATH, loginHref } from '@/lib/auth/nextPath';

import { createQueryClient } from './queryClient';

type LoginRedirect = {
  /** 로그인한 뒤 돌아올 경로를 담아 로그인 화면을 연다. 경로가 없으면 지금 화면이다 */
  openLogin: (next?: string) => void;
  /** 로그인이 필요한 오류면 로그인 화면을 열고 true를 돌려준다. TanStack Query를 거치지 않은 요청에 쓴다 */
  redirectIfLoggedOut: (error: unknown) => boolean;
};

const LoginRedirectContext = createContext<LoginRedirect>({
  openLogin: () => undefined,
  redirectIfLoggedOut: () => false,
});

export const useLoginRedirect = () => useContext(LoginRedirectContext);

export function ApiProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const href = useUnstableGlobalHref();
  const current = useRef({ href, opening: false });
  useEffect(() => {
    current.current = { href, opening: false };
  }, [href]);

  // 웹과 달리 원래 화면을 남겨 두고 위에 연다. 입력하던 내용이 남고, 뒤로 가기로 앱이 끝나지 않는다
  const openLogin = useCallback((next?: string) => {
    const { href: from, opening } = current.current;
    // 한 화면의 요청 여러 개가 함께 401을 받아도 한 번만 엶
    if (!opening && from.split(/[?#]/)[0] !== LOGIN_PATH) {
      current.current.opening = true;
      router.push(loginHref(next ?? from));
    }
  }, [router]);

  // 001 FR-009: 로그인이 필요하면 로그인 화면으로 이동
  const redirectIfLoggedOut = useCallback(
    (error: unknown) => {
      if (errorKind(error) !== 'login') {
        return false;
      }
      openLogin();
      return true;
    },
    [openLogin],
  );
  const [{ queryClient, errorListeners }] = useState(() => {
    const listeners = new Set<(error: unknown) => void>();
    return {
      errorListeners: listeners,
      queryClient: createQueryClient((error) => listeners.forEach((listener) => listener(error))),
    };
  });
  useEffect(() => {
    errorListeners.add(redirectIfLoggedOut);
    return () => void errorListeners.delete(redirectIfLoggedOut);
  }, [errorListeners, redirectIfLoggedOut]);
  const value = useMemo(() => ({ openLogin, redirectIfLoggedOut }), [openLogin, redirectIfLoggedOut]);

  return (
    <LoginRedirectContext value={value}>
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    </LoginRedirectContext>
  );
}
