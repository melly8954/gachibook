'use client';

import { formatPhone } from '@gachibook/shared';
import { ChevronDown } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { useEffect, useId, useState } from 'react';

import { useConfirmLeave } from '@/components/form/LeaveScope';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { isWide } from '@/lib/layout/useIsWide';
import type { MyInfo } from '@/lib/member/session';

import { PasswordForm } from './PasswordForm';
import { ProfileForm } from './ProfileForm';
import { AccountArea, WithdrawButton } from './Withdrawal';

/** C-18 회원 정보 수정 (004 FR-003, FR-004) */
export default function Page() {
  return (
    <div className="mx-auto max-w-[760px]">
      <ScreenHeader title="회원 정보 수정" />
      <AccountArea>{(member) => <PhoneOnlyEdit member={member} />}</AccountArea>
    </div>
  );
}

/** 넓은 화면에서 열면 같은 일을 하는 내 정보(C-11)로 보낸다 (004 screens 1장) */
function PhoneOnlyEdit({ member }: { member: MyInfo }) {
  const router = useRouter();
  // 휴대폰을 돌려 넓어져도 고치던 입력이 남게, 열 때의 폭만 봄
  const [openedWide] = useState(isWide);
  useEffect(() => {
    if (openedWide) {
      router.replace('/me');
    }
  }, [openedWide, router]);
  return openedWide ? null : <Edit member={member} />;
}

type EditTarget = 'profile' | 'password' | 'withdraw';

const rowButtonId = (target: EditTarget) => `edit-${target}`;

function Edit({ member }: { member: MyInfo }) {
  const confirmLeave = useConfirmLeave();
  const [editing, setEditing] = useState<EditTarget | null>(null);
  const row = (target: EditTarget) => ({
    target,
    open: editing === target,
    onToggle: () => confirmLeave(() => setEditing(editing === target ? null : target)),
  });
  const finish = (target: EditTarget) => {
    setEditing(null);
    // 양식이 사라지며 초점을 잃지 않게 그 줄로 돌려줌
    requestAnimationFrame(() => document.getElementById(rowButtonId(target))?.focus());
  };
  return (
    <div className="flex flex-col gap-8 max-md:pt-2">
      <dl className="grid grid-cols-[96px_1fr] gap-3">
        <dt className="text-text-muted">이메일</dt>
        <dd className="break-all">{member.email}</dd>
        <dt className="text-text-muted">이름</dt>
        <dd className="break-words">{member.name}</dd>
        <dt className="text-text-muted">연락처</dt>
        <dd>{formatPhone(member.phone)}</dd>
      </dl>
      <div>
        <EditRow label="이름·연락처 바꾸기" {...row('profile')}>
          <ProfileForm member={member} onSaved={() => finish('profile')} />
        </EditRow>
        <EditRow label="비밀번호 바꾸기" {...row('password')}>
          <PasswordForm onSaved={() => finish('password')} />
        </EditRow>
      </div>
      <EditRow muted label="회원 탈퇴" {...row('withdraw')}>
        <p className="mb-4">
          탈퇴하면 바로 서비스를 쓸 수 없고, 7일 뒤에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수 있어요.
        </p>
        <WithdrawButton className="w-full" />
      </EditRow>
    </div>
  );
}

type EditRowProps = {
  target: EditTarget;
  label: string;
  /** 탈퇴처럼 눈에 덜 띄어야 하는 줄 */
  muted?: boolean;
  open: boolean;
  onToggle: () => void;
  children: React.ReactNode;
};

/** 누르면 같은 화면 안에서 내용이 펼쳐지는 줄 (004 C-18) */
function EditRow({ target, label, muted = false, open, onToggle, children }: EditRowProps) {
  const id = useId();
  return (
    <div className="border-b border-divider">
      <button
        type="button"
        id={rowButtonId(target)}
        aria-expanded={open}
        aria-controls={id}
        onClick={onToggle}
        className={`flex min-h-14 w-full items-center justify-between gap-3 text-left ${muted ? 'text-text-muted' : ''}`}
      >
        {label}
        <ChevronDown aria-hidden className={`size-5 text-text-muted ${open ? 'rotate-180' : ''}`} />
      </button>
      <div id={id} className={open ? 'pt-2 pb-6 md:max-w-[400px]' : undefined}>
        {open && children}
      </div>
    </div>
  );
}
