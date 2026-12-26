'use client';

import Link from 'next/link';

import { GuestOnly } from '@/components/member/GuestOnly';
import { LoginForm } from '@/components/member/LoginForm';
import { Notice } from '@/components/member/Notice';
import { ButtonLink } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';
import { toHostCenter } from '@/lib/member/useEnter';

/** H-01 로그인 (001 FR-003, 005 H-01) */
export default function Page() {
  const { name } = useArea();
  return (
    <main className="flex min-h-screen items-center justify-center bg-surface px-4 py-12">
      <section className="flex w-full max-w-[420px] flex-col gap-5 rounded-admin-card border border-divider bg-card p-8">
        <p className="flex items-center gap-2 font-bold">
          <span aria-hidden className="size-7 rounded-admin-control bg-primary-fill" />
          {name}
        </p>
        <div>
          <h1 className="text-admin-title">로그인</h1>
          <p className="mt-1 text-text-muted">가치북 회원 계정으로 로그인해요.</p>
        </div>
        <GuestOnly destination={toHostCenter}>
          <LoginForm destination={toHostCenter} />
          <div className="flex justify-center">
            <ButtonLink variant="text" href="/password-reset">
              비밀번호 재설정
            </ButtonLink>
          </div>
          <Notice>
            아직 호스트가 아니라면 손님 웹의{' '}
            <Link href="/me/host-application" className="font-bold text-primary underline">
              호스트 입점 신청
            </Link>
            에서 먼저 신청해 주세요.
          </Notice>
        </GuestOnly>
      </section>
    </main>
  );
}
