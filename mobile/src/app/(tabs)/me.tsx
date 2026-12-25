import { formatDateTime, formatPhone, POLITE_COPY, TERMS_KINDS } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'expo-router';
import ChevronDown from 'lucide-react-native/icons/chevron-down';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import ChevronUp from 'lucide-react-native/icons/chevron-up';
import UserRound from 'lucide-react-native/icons/user-round';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { useToast } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { QueryView } from '@/components/list/QueryView';
import { Notice } from '@/components/member/Notice';
import { PasswordForm } from '@/components/member/PasswordForm';
import { ProfileForm } from '@/components/member/ProfileForm';
import { WithdrawDialog } from '@/components/member/WithdrawDialog';
import { ThemePicker } from '@/components/theme/ThemePicker';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useActionError } from '@/lib/api/useActionError';
import { endLogin, logout, useMember, type MyInfo } from '@/lib/member/session';
import { useColors } from '@/lib/theme/useColors';

/** C-11 내 정보 (004 FR-003, FR-004, 001 FR-020). 로그인 전에도 열 수 있다 */
export default function MeScreen() {
  const query = useMember();
  const [deletionScheduledAt, setDeletionScheduledAt] = useState<string | null>(null);
  // 탭 화면은 닫히지 않으므로, 다시 로그인하면 지난 탈퇴 안내를 지움
  if (query.data && deletionScheduledAt !== null) {
    setDeletionScheduledAt(null);
  }
  return (
    <Screen tab title="내 정보">
      {/* 전에 읽어 둔 version으로 고치면 충돌하므로 새로 받은 뒤에 보임 */}
      <QueryView query={query} fresh>
        {(member) =>
          member ? (
            <Member key={member.id} member={member} onWithdrawn={setDeletionScheduledAt} />
          ) : (
            <View className="gap-8">
              <Guest deletionScheduledAt={deletionScheduledAt} />
              <CommonSections />
            </View>
          )
        }
      </QueryView>
    </Screen>
  );
}

function Guest({ deletionScheduledAt }: { deletionScheduledAt: string | null }) {
  const router = useRouter();
  return (
    <View className="gap-4">
      {deletionScheduledAt && (
        <Notice>
          {`탈퇴했어요. ${formatDateTime(deletionScheduledAt)}에 개인정보를 삭제해요. 그 전에 로그인하면 탈퇴를 철회할 수 있어요.`}
        </Notice>
      )}
      <View className="gap-1">
        <AppText accessibilityRole="header" variant="title">
          로그인하고 예약을 관리해 보세요
        </AppText>
        <AppText tone="muted">로그인하면 예약과 내 정보를 볼 수 있어요.</AppText>
      </View>
      <View className="flex-row gap-2">
        <Button variant="primary" className="flex-1" onPress={() => router.push('/login?next=%2Fme')}>
          로그인
        </Button>
        <Button className="flex-1" onPress={() => router.push('/signup?next=%2Fme')}>
          회원가입
        </Button>
      </View>
    </View>
  );
}

type EditTarget = 'profile' | 'password';

type MemberProps = { member: MyInfo; onWithdrawn: (deletionScheduledAt: string) => void };

function Member({ member, onWithdrawn }: MemberProps) {
  const colors = useColors();
  const queryClient = useQueryClient();
  const toast = useToast();
  const showActionError = useActionError();
  const [editing, setEditing] = useState<EditTarget | null>(null);
  const [dirty, setDirty] = useState(false);
  const [leave, setLeave] = useState<(() => void) | null>(null);
  const [withdrawing, setWithdrawing] = useState(false);

  // 001 FR-012: 고치던 양식을 접거나 다른 양식을 열 때도 나갈지 물음
  const confirmLeave = (go: () => void) => (dirty ? setLeave(() => go) : go());
  const toggle = (target: EditTarget) => confirmLeave(() => setEditing(editing === target ? null : target));
  const editForm = { onSaved: () => setEditing(null), onDirtyChange: setDirty };

  return (
    <View className="gap-8">
      <View className="flex-row items-center gap-3">
        <View className="size-14 items-center justify-center rounded-pill bg-category-4">
          <UserRound color={colors.text} size={24} />
        </View>
        <View className="flex-1">
          <AppText accessibilityRole="header" variant="title">
            {member.name}
          </AppText>
          <AppText variant="caption" tone="muted">
            {member.email}
          </AppText>
          <AppText variant="caption" tone="muted">
            {formatPhone(member.phone)}
          </AppText>
        </View>
      </View>
      <Section title="계정">
        <View>
          <EditRow label="이름·연락처 바꾸기" open={editing === 'profile'} onToggle={() => toggle('profile')}>
            <ProfileForm member={member} {...editForm} />
          </EditRow>
          <EditRow label="비밀번호 바꾸기" open={editing === 'password'} onToggle={() => toggle('password')}>
            <PasswordForm {...editForm} />
          </EditRow>
        </View>
      </Section>
      <CommonSections />
      <View className="-mx-4 flex-row justify-between">
        <Button
          variant="text"
          tone="muted"
          onPress={() =>
            confirmLeave(() => {
              logout(queryClient).then(() => toast.success('로그아웃했어요.'), showActionError);
            })
          }
        >
          로그아웃
        </Button>
        <Button variant="text" tone="muted" onPress={() => setWithdrawing(true)}>
          회원 탈퇴
        </Button>
      </View>
      {withdrawing && (
        <WithdrawDialog
          onClose={() => setWithdrawing(false)}
          onWithdrawn={async (deletionScheduledAt) => {
            await endLogin(queryClient);
            onWithdrawn(deletionScheduledAt);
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

type EditRowProps = { label: string; open: boolean; onToggle: () => void; children: React.ReactNode };

/** 누르면 같은 화면 안에서 양식이 펼쳐지는 줄 (004 C-11) */
function EditRow({ label, open, onToggle, children }: EditRowProps) {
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
        <AppText className="flex-1">{label}</AppText>
        <Icon color={colors.textMuted} size={20} />
      </Pressable>
      {open && <View className="pb-6 pt-2">{children}</View>}
    </View>
  );
}

/** 로그인과 관계없이 보이는 내용 */
function CommonSections() {
  const router = useRouter();
  const colors = useColors();
  return (
    <>
      <Section title="화면 모드">
        <ThemePicker />
        <AppText variant="caption" tone="muted">
          이 기기에만 적용돼요.
        </AppText>
      </Section>
      <Section title="안내">
        <View>
          {TERMS_KINDS.filter(({ type }) => type !== 'PRIVACY_CONSENT').map(({ slug, label }) => (
            <Pressable
              key={slug}
              accessibilityRole="link"
              accessibilityLabel={label}
              onPress={() => router.push({ pathname: '/terms/[type]', params: { type: slug } })}
              className="min-h-14 flex-row items-center justify-between gap-3 border-b border-divider"
            >
              <AppText className="flex-1">{label}</AppText>
              <ChevronRight color={colors.textMuted} size={20} />
            </Pressable>
          ))}
        </View>
      </Section>
    </>
  );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <View className="gap-2">
      <AppText accessibilityRole="header" variant="subtitle">
        {title}
      </AppText>
      {children}
    </View>
  );
}
