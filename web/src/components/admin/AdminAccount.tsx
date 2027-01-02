'use client';

import { LogOut, UserRound } from 'lucide-react';
import { useState } from 'react';

import { ManageAccountMenu } from '@/components/layout/ManageAccountMenu';
import { Button } from '@/components/ui/Button';
import { roleNames } from '@/lib/admin/roles';
import { ACCOUNT_PATH, AUTH_API, type MyAccount } from '@/lib/admin/session';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { AREAS } from '@/lib/area/area';

function useAdminLogout() {
  const [pending, setPending] = useState(false);
  const showActionError = useActionError();
  const logout = async () => {
    setPending(true);
    try {
      await apiFetch(`${AUTH_API}/logout`, { method: 'POST' });
      // 받아 둔 관리 데이터가 다음 사람에게 남지 않게 화면을 새로 엶
      window.location.replace(AREAS.admin.login);
    } catch (error) {
      showActionError(error);
      setPending(false);
    }
  };
  return { pending, logout: () => void logout() };
}

/** 왼쪽 메뉴 맨 아래의 계정 버튼 (ui-design 6장, 002 admin-screens 3장) */
export function AdminAccount({ account }: { account: MyAccount }) {
  const { pending, logout } = useAdminLogout();
  return (
    <ManageAccountMenu
      name={account.name}
      detail={roleNames(account.roles)}
      items={[
        { label: '내 계정', icon: UserRound, href: ACCOUNT_PATH },
        { label: '로그아웃', icon: LogOut, disabled: pending, onSelect: logout },
      ]}
    />
  );
}

/** 메뉴가 없는, 비밀번호를 바꿔야 하는 계정의 로그아웃 (002 A-03) */
export function AdminLogoutButton() {
  const { pending, logout } = useAdminLogout();
  return (
    <Button onClick={logout} loading={pending}>
      로그아웃
    </Button>
  );
}
