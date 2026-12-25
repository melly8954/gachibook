import { formatDateTime, formatPhone, POLITE_COPY } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import ChevronDown from 'lucide-react-native/icons/chevron-down';
import ChevronUp from 'lucide-react-native/icons/chevron-up';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { Screen } from '@/components/layout/Screen';
import { MemberOnly } from '@/components/member/MemberOnly';
import { PasswordForm } from '@/components/member/PasswordForm';
import { ProfileForm } from '@/components/member/ProfileForm';
import { WithdrawDialog } from '@/components/member/WithdrawDialog';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { endLogin, type MyInfo } from '@/lib/member/session';
import { useColors } from '@/lib/theme/useColors';

/** C-18 회원 정보 수정 (004 FR-003, FR-004) */
export default function MeEditScreen() {
  const router = useRouter();
  const [deletionScheduledAt, setDeletionScheduledAt] = useState<string | null>(null);
  return (
    <Screen title="회원 정보 수정">
      {/* 전에 읽어 둔 version으로 고치면 충돌하므로 새로 받은 뒤에 보임 */}
      <MemberOnly fresh leaving={deletionScheduledAt !== null}>
        {(member) => <Edit key={member.id} member={member} onWithdrawn={setDeletionScheduledAt} />}
      </MemberOnly>
      <ConfirmDialog
        open={deletionScheduledAt !== null}
        title="탈퇴했어요"
        body={
          deletionScheduledAt
            ? `${formatDateTime(deletionScheduledAt)}에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수 있어요.`
            : undefined
        }
        onClose={() => router.dismissTo('/')}
      />
    </Screen>
  );
}

type EditTarget = 'profile' | 'password' | 'withdraw';

function Edit({ member, onWithdrawn }: { member: MyInfo; onWithdrawn: (deletionScheduledAt: string) => void }) {
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState<EditTarget | null>(null);
  const [dirty, setDirty] = useState(false);
  const [leave, setLeave] = useState<(() => void) | null>(null);
  const [withdrawing, setWithdrawing] = useState(false);

  // 001 FR-012: 고치던 양식을 접거나 다른 양식을 열 때도 나갈지 물음
  const toggle = (target: EditTarget) => {
    const go = () => setEditing(editing === target ? null : target);
    if (dirty) {
      setLeave(() => go);
    } else {
      go();
    }
  };
  const editForm = { onSaved: () => setEditing(null), onDirtyChange: setDirty };

  return (
    <View className="gap-8 pt-2">
      <View className="gap-3">
        <InfoRow label="이메일" value={member.email} />
        <InfoRow label="이름" value={member.name} />
        <InfoRow label="연락처" value={formatPhone(member.phone)} />
      </View>
      <View>
        <EditRow label="이름·연락처 바꾸기" open={editing === 'profile'} onToggle={() => toggle('profile')}>
          <ProfileForm member={member} {...editForm} />
        </EditRow>
        <EditRow label="비밀번호 바꾸기" open={editing === 'password'} onToggle={() => toggle('password')}>
          <PasswordForm {...editForm} />
        </EditRow>
      </View>
      <EditRow muted label="회원 탈퇴" open={editing === 'withdraw'} onToggle={() => toggle('withdraw')}>
        <View className="gap-4">
          <AppText>
            탈퇴하면 바로 서비스를 쓸 수 없고, 7일 뒤에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수 있어요.
          </AppText>
          <Button onPress={() => setWithdrawing(true)}>회원 탈퇴</Button>
        </View>
      </EditRow>
      {withdrawing && (
        <WithdrawDialog
          onClose={() => setWithdrawing(false)}
          onWithdrawn={async (deletionScheduledAt) => {
            onWithdrawn(deletionScheduledAt);
            await endLogin(queryClient);
          }}
        />
      )}
      <ConfirmDialog
        open={leave !== null}
        title={POLITE_COPY.leaveTitle}
        body={POLITE_COPY.leaveBody}
        confirmLabel="나가기"
        closeLabel="머무르기"
        onConfirm={() => {
          setLeave(null);
          leave?.();
        }}
        onClose={() => setLeave(null)}
      />
    </View>
  );
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <View accessible className="flex-row gap-3">
      <AppText tone="muted" className="w-24">
        {label}
      </AppText>
      <AppText className="flex-1">{value}</AppText>
    </View>
  );
}

type EditRowProps = {
  label: string;
  /** 탈퇴처럼 눈에 덜 띄어야 하는 줄 */
  muted?: boolean;
  open: boolean;
  onToggle: () => void;
  children: React.ReactNode;
};

/** 누르면 같은 화면 안에서 내용이 펼쳐지는 줄 (004 C-18) */
function EditRow({ label, muted = false, open, onToggle, children }: EditRowProps) {
  const colors = useColors();
  const Icon = open ? ChevronUp : ChevronDown;
  return (
    <View className="border-b border-divider">
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityState={{ expanded: open }}
        onPress={onToggle}
        className="min-h-14 flex-row items-center justify-between gap-3"
      >
        <AppText tone={muted ? 'muted' : 'default'} className="flex-1">
          {label}
        </AppText>
        <Icon color={colors.textMuted} size={20} />
      </Pressable>
      {open && <View className="pb-6 pt-2">{children}</View>}
    </View>
  );
}
