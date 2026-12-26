'use client';

import { AccountPanel } from '@/components/member/AccountPanel';
import { GuestOnly } from '@/components/member/GuestOnly';
import { LoginForm } from '@/components/member/LoginForm';
import { ButtonLink } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';
import { useWithNext } from '@/lib/member/useEnter';

/** C-07 로그인 (004 FR-001, FR-004) */
export default function Page() {
  return (
    <AccountPanel bare centered title="로그인">
      <GuestOnly>
        <Login />
      </GuestOnly>
    </AccountPanel>
  );
}

function Login() {
  const { name } = useArea();
  const withNext = useWithNext();
  return (
    <>
      <div className="text-center max-md:pb-3">
        <p className="text-display text-primary">{name}</p>
        <p className="text-text-muted">같이 찾고, 가치 있게 예약해요</p>
      </div>
      <LoginForm />
      <div className="flex items-center justify-center">
        <ButtonLink variant="text" href={withNext('/password-reset')}>
          비밀번호 재설정
        </ButtonLink>
        <span aria-hidden className="h-4 border-l border-divider" />
        <ButtonLink variant="text" href={withNext('/signup')}>
          회원가입
        </ButtonLink>
      </div>
    </>
  );
}
