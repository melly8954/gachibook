'use client';

import { formatPhone } from '@gachibook/shared';
import { LogOut, UserRound } from 'lucide-react';
import { useRef, useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { useConfirmLeave } from '@/components/form/LeaveScope';
import { useLogout } from '@/components/member/LogoutProvider';
import { Button, ButtonLink } from '@/components/ui/Button';
import { AREAS } from '@/lib/area/area';
import type { MyInfo } from '@/lib/member/session';

import { PasswordForm } from './edit/PasswordForm';
import { ProfileForm } from './edit/ProfileForm';
import { WithdrawButton } from './edit/Withdrawal';

const CARD = 'rounded-card border border-divider bg-card p-6 shadow-card';

/** 넓은 화면의 내 정보. 회원 정보 수정(C-18)의 일까지 한 화면에서 한다 (004 C-11, ui-design 8장) */
export function WideAccount({ member }: { member: MyInfo }) {
  const logout = useLogout();
  const confirmLeave = useConfirmLeave();
  const [editing, setEditing] = useState<'profile' | 'password' | null>(null);
  const opener = useRef<HTMLButtonElement>(null);
  const open = (target: 'profile' | 'password', button: HTMLButtonElement) => {
    opener.current = button;
    setEditing(target);
  };
  const close = () => {
    setEditing(null);
    // 이탈 경고와 함께 닫히면 아직 열린 경고 창에 막혀 브라우저가 초점을 돌려주지 못함
    requestAnimationFrame(() => opener.current?.focus());
  };
  const askClose = () => confirmLeave(close);
  return (
    <div className="flex flex-col gap-4">
      <div className={`${CARD} flex items-center gap-5`}>
        {/* 나중에 프로필 사진을 넣을 자리 */}
        <span
          aria-hidden
          className="flex size-22 shrink-0 items-center justify-center rounded-pill bg-category-4 text-text"
        >
          <UserRound className="size-10" />
        </span>
        <div className="min-w-0 flex-1">
          <p className="text-title break-words">{member.name}</p>
          <p className="break-all text-text-muted">{member.email}</p>
        </div>
        <Button variant="subtle" onClick={logout.ask}>
          <LogOut aria-hidden className="size-5" />
          로그아웃
        </Button>
      </div>
      <AccountCard
        title="기본 정보"
        action={
          <Button aria-label="기본 정보 바꾸기" onClick={(event) => open('profile', event.currentTarget)}>
            바꾸기
          </Button>
        }
      >
        <dl className="mt-4 grid grid-cols-[96px_1fr] gap-3">
          <dt className="text-text-muted">이름</dt>
          <dd className="break-words">{member.name}</dd>
          <dt className="text-text-muted">연락처</dt>
          <dd>{formatPhone(member.phone)}</dd>
          <dt className="text-text-muted">이메일</dt>
          <dd className="break-all">
            {member.email} <span className="text-caption text-text-muted">바꿀 수 없어요</span>
          </dd>
        </dl>
      </AccountCard>
      <AccountCard
        title="비밀번호"
        note="바꾸면 다른 기기에서는 로그아웃돼요."
        action={
          <Button aria-label="비밀번호 바꾸기" onClick={(event) => open('password', event.currentTarget)}>
            바꾸기
          </Button>
        }
      />
      <AccountCard
        title="호스트"
        note={member.host ? '프로그램과 받은 예약을 관리해요.' : '프로그램을 열고 싶다면 입점을 신청해 주세요.'}
        action={
          <ButtonLink href={member.host ? AREAS.host.home : '/me/host-application'}>
            {member.host ? '호스트 센터' : '호스트 입점 신청'}
          </ButtonLink>
        }
      />
      <AccountCard
        title="회원 탈퇴"
        note="탈퇴하면 바로 서비스를 쓸 수 없고, 7일 뒤에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수 있어요."
        action={<WithdrawButton />}
      />
      <Dialog content open={editing === 'profile'} title="기본 정보 바꾸기" onEscape={askClose}>
        <div className="mt-5">
          {editing === 'profile' && <ProfileForm member={member} onSaved={close} onClose={askClose} />}
        </div>
      </Dialog>
      <Dialog content open={editing === 'password'} title="비밀번호 바꾸기" onEscape={askClose}>
        <div className="mt-5">{editing === 'password' && <PasswordForm onSaved={close} onClose={askClose} />}</div>
      </Dialog>
    </div>
  );
}

type AccountCardProps = { title: string; note?: string; action: React.ReactNode; children?: React.ReactNode };

function AccountCard({ title, note, action, children }: AccountCardProps) {
  return (
    <section className={CARD}>
      <div className="flex items-center justify-between gap-6">
        <div className="min-w-0">
          <h2 className="text-subtitle">{title}</h2>
          {note && <p className="mt-1 text-caption text-text-muted">{note}</p>}
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}
