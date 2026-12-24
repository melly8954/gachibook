'use client';

import { formatDateTime, formatPhone, TERMS_KINDS } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { ChevronDown, ChevronRight, UserRound } from 'lucide-react';
import Link from 'next/link';
import { useId, useState } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { LeaveScope, useConfirmLeave } from '@/components/form/LeaveScope';
import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { ThemePicker } from '@/components/theme/ThemePicker';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { forgetMember, useMember, type MyInfo } from '@/lib/member/session';

import { PasswordForm } from './PasswordForm';
import { ProfileForm } from './ProfileForm';
import { WithdrawDialog } from './WithdrawDialog';

/** C-11 내 정보 (004 FR-003, FR-004, 001 FR-020). 로그인 전에도 열 수 있다 */
export default function Page() {
  const query = useMember();
  const [deletionScheduledAt, setDeletionScheduledAt] = useState<string | null>(null);
  return (
    <LeaveScope>
      <div className="mx-auto max-w-[760px]">
        <ScreenHeader title="내 정보" />
        {/* 전에 읽어 둔 version으로 고치면 충돌하므로 새로 받은 뒤에 보임 */}
        <QueryView query={query} fresh>
          {(member) => (
            <div className="flex flex-col gap-8">
              {member ? (
                <Account member={member} />
              ) : (
                <Guest deletionScheduledAt={deletionScheduledAt} />
              )}
              <Section title="화면 모드">
                <ThemePicker />
                <p className="text-caption text-text-muted">이 기기에만 적용돼요.</p>
              </Section>
              <Section title="안내">
                <TermsLinks />
              </Section>
              {member && <AccountActions onWithdrawn={setDeletionScheduledAt} />}
            </div>
          )}
        </QueryView>
      </div>
    </LeaveScope>
  );
}

function Guest({ deletionScheduledAt }: { deletionScheduledAt: string | null }) {
  return (
    <section className="flex flex-col gap-4">
      {deletionScheduledAt && (
        <Notice>
          탈퇴했어요. {formatDateTime(deletionScheduledAt)}에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수
          있어요.
        </Notice>
      )}
      <div>
        <h2 className="text-title">로그인하고 예약을 관리해 보세요</h2>
        <p className="mt-1 text-text-muted">로그인하면 예약과 내 정보를 볼 수 있어요.</p>
      </div>
      <div className="flex gap-2 md:max-w-[400px]">
        <ButtonLink variant="primary" href="/login?next=%2Fme" className="flex-1">
          로그인
        </ButtonLink>
        <ButtonLink href="/signup?next=%2Fme" className="flex-1">
          회원가입
        </ButtonLink>
      </div>
    </section>
  );
}

type EditTarget = 'profile' | 'password';

const rowButtonId = (target: EditTarget) => `edit-${target}`;

function Account({ member }: { member: MyInfo }) {
  const confirmLeave = useConfirmLeave();
  const [editing, setEditing] = useState<EditTarget | null>(null);
  const toggle = (target: EditTarget) => confirmLeave(() => setEditing(editing === target ? null : target));
  const finish = (target: EditTarget) => {
    setEditing(null);
    // 양식이 사라지며 초점을 잃지 않게 그 줄로 돌려줌
    requestAnimationFrame(() => document.getElementById(rowButtonId(target))?.focus());
  };
  return (
    <>
      <section className="flex items-center gap-3">
        <span
          aria-hidden
          className="flex size-14 shrink-0 items-center justify-center rounded-pill bg-category-4 text-text"
        >
          <UserRound className="size-6" />
        </span>
        <div className="min-w-0">
          <h2 className="text-title break-words">{member.name}</h2>
          <p className="text-caption break-all text-text-muted">{member.email}</p>
          <p className="text-caption text-text-muted">{formatPhone(member.phone)}</p>
        </div>
      </section>
      <Section title="계정">
        <div>
          <EditRow
            target="profile"
            label="이름·연락처 바꾸기"
            open={editing === 'profile'}
            onToggle={() => toggle('profile')}
          >
            <ProfileForm member={member} onSaved={() => finish('profile')} />
          </EditRow>
          <EditRow
            target="password"
            label="비밀번호 바꾸기"
            open={editing === 'password'}
            onToggle={() => toggle('password')}
          >
            <PasswordForm onSaved={() => finish('password')} />
          </EditRow>
        </div>
      </Section>
    </>
  );
}

/** 누르면 같은 화면 안에서 양식이 펼쳐지는 줄 (004 C-11) */
function EditRow({
  target,
  label,
  open,
  onToggle,
  children,
}: {
  target: EditTarget;
  label: string;
  open: boolean;
  onToggle: () => void;
  children: React.ReactNode;
}) {
  const id = useId();
  return (
    <div className="border-b border-divider">
      <button
        type="button"
        id={rowButtonId(target)}
        aria-expanded={open}
        aria-controls={id}
        onClick={onToggle}
        className="flex min-h-14 w-full items-center justify-between gap-3 text-left"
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

function TermsLinks() {
  return (
    <div>
      {TERMS_KINDS.filter(({ type }) => type !== 'PRIVACY_CONSENT').map(({ slug, label }) => (
        <Link
          key={slug}
          href={`/terms/${slug}`}
          className="flex min-h-14 items-center justify-between gap-3 border-b border-divider"
        >
          {label}
          <ChevronRight aria-hidden className="size-5 text-text-muted" />
        </Link>
      ))}
    </div>
  );
}

function AccountActions({ onWithdrawn }: { onWithdrawn: (deletionScheduledAt: string) => void }) {
  const queryClient = useQueryClient();
  const toast = useToast();
  const showActionError = useActionError();
  const confirmLeave = useConfirmLeave();
  const [loggingOut, setLoggingOut] = useState(false);
  const [withdrawing, setWithdrawing] = useState(false);

  const logout = async () => {
    setLoggingOut(true);
    try {
      await apiFetch('/api/auth/logout', { method: 'POST' });
      await forgetMember(queryClient);
      toast.success('로그아웃했어요.');
    } catch (error) {
      showActionError(error);
      setLoggingOut(false);
    }
  };

  return (
    <div className="-mx-5 flex justify-between">
      <Button variant="text" onClick={() => confirmLeave(() => void logout())} loading={loggingOut} className="text-text-muted!">
        로그아웃
      </Button>
      <Button variant="text" onClick={() => setWithdrawing(true)} className="text-text-muted!">
        회원 탈퇴
      </Button>
      {withdrawing && (
        <WithdrawDialog
          onClose={() => setWithdrawing(false)}
          onWithdrawn={async (deletionScheduledAt) => {
            onWithdrawn(deletionScheduledAt);
            await forgetMember(queryClient);
          }}
        />
      )}
    </div>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-2">
      <h2 className="text-subtitle">{title}</h2>
      {children}
    </section>
  );
}
