'use client';

import { useState } from 'react';

import { Button, ButtonLink } from '@/components/ui/Button';
import { roleNames } from '@/lib/admin/roles';
import { ACCOUNT_PATH, AUTH_API, type MyAccount } from '@/lib/admin/session';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { AREAS } from '@/lib/area/area';

/** 상단 바 오른쪽. 로그인을 마치지 않았으면 로그아웃만 보인다 (ui-design 6장, 002 A-03) */
export function AdminTopbar({ account }: { account: MyAccount | null }) {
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

  return (
    <>
      {account && (
        <>
          <p>
            <span className="font-bold">{account.name}</span>{' '}
            <span className="text-text-muted">{roleNames(account.roles)}</span>
          </p>
          <ButtonLink href={ACCOUNT_PATH} variant="text">
            내 계정
          </ButtonLink>
        </>
      )}
      <Button onClick={() => void logout()} loading={pending}>
        로그아웃
      </Button>
    </>
  );
}
