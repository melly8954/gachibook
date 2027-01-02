'use client';

import { errorKind } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { usePathname, useRouter } from 'next/navigation';
import { createContext, useContext, useEffect } from 'react';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { SaveBarArea } from '@/components/form/SaveBar';
import { ManageFrame } from '@/components/layout/ManageFrame';
import { Skeleton } from '@/components/list/Skeleton';
import { ACCOUNT_PATH, readLogin, readStage, stageUrl, watchActivity, type OperatorLogin } from '@/lib/admin/session';
import { LOGIN_QUERY_KEY, useLoginRedirect } from '@/lib/api/ApiProvider';
import { returnPath } from '@/lib/auth/nextPath';

import { AdminAccount, AdminLogoutButton } from './AdminAccount';
import { adminMenu } from './AdminMenu';

const LoginContext = createContext<OperatorLogin | null>(null);

/** 콘솔을 보고 있는 로그인. 확인하기 전이면 null이다 */
export const useOperatorLogin = () => useContext(LoginContext);

/** 메뉴와 로그인 확인이 있는 관리자 콘솔의 뼈대 (002 admin-screens 2·3장) */
export function AdminConsole({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const redirectIfLoggedOut = useLoginRedirect();
  const { data, error, isFetchedAfterMount, refetch } = useQuery({ queryKey: LOGIN_QUERY_KEY, queryFn: readLogin });

  // 로그아웃한 뒤 뒤로 가기로 돌아왔을 때 전에 받아 둔 이름과 메뉴가 보이지 않게 함
  const login = isFetchedAfterMount && data ? data : null;
  const active = login?.stage === 'ACTIVE';
  // 002 FR-004: 비밀번호를 바꿔야 하는 계정은 내 계정 화면만 쓸 수 있음
  const mustChangePassword = login?.stage === 'PASSWORD_CHANGE_REQUIRED' && pathname === ACCOUNT_PATH;
  const allowed = active || mustChangePassword;

  useEffect(() => {
    if (login && !allowed) {
      router.replace(stageUrl(login.stage, returnPath(window.location.pathname + window.location.search)));
    }
  }, [login, allowed, router]);

  useEffect(() => {
    if (!active) {
      return;
    }
    return watchActivity({
      notify: () => void refetch(),
      checkLogin: () => void readStage().catch(redirectIfLoggedOut),
    });
  }, [active, refetch, redirectIfLoggedOut]);

  return (
    <ManageFrame
      menu={mustChangePassword ? undefined : adminMenu(login?.account?.menuGroups ?? [])}
      account={login?.account && <AdminAccount account={login.account} />}
      topRight={mustChangePassword && <AdminLogoutButton />}
    >
      {!allowed &&
        (error && errorKind(error) !== 'login' ? (
          <ErrorScreen error={error} onRetry={() => void refetch()} />
        ) : (
          <Skeleton />
        ))}
      {/* 없는 주소가 404로 응답하고 화면의 데이터도 함께 불러오게, 확인하는 동안에도 가려 둔 채 그림 */}
      <div hidden={!allowed} className="flex flex-1 flex-col">
        <LoginContext value={login}>
          <SaveBarArea>{children}</SaveBarArea>
        </LoginContext>
      </div>
    </ManageFrame>
  );
}
