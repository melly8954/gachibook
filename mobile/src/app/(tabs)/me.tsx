import { formatPhone } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { useFocusEffect, useRouter } from 'expo-router';
import ChevronRight from 'lucide-react-native/icons/chevron-right';
import UserRound from 'lucide-react-native/icons/user-round';
import { useCallback, useState } from 'react';
import { Pressable, View } from 'react-native';

import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { useToast } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { MemberOnly } from '@/components/member/MemberOnly';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';
import { useActionError } from '@/lib/api/useActionError';
import { logout, type MyInfo } from '@/lib/member/session';
import { useColors } from '@/lib/theme/useColors';

/** C-11 내 정보 (004 FR-001, FR-003) */
export default function MeScreen() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const toast = useToast();
  const showActionError = useActionError();
  const [asking, setAsking] = useState(false);
  const [leaving, setLeaving] = useState(false);
  // 탭 화면은 떠나도 남아 있으므로, 다음에 열 때는 다시 로그인 여부를 보게 함
  useFocusEffect(useCallback(() => () => setLeaving(false), []));

  const leave = () => {
    setAsking(false);
    setLeaving(true);
    router.dismissTo('/');
    logout(queryClient).then(() => toast.success('로그아웃했어요.'), showActionError);
  };

  return (
    <Screen tab title="내 정보">
      <MemberOnly leaving={leaving}>
        {(member) => (
          // 내용이 짧아도 로그아웃이 하단 탭 바로 위에 오게 함 (004 C-11)
          <View className="grow justify-between gap-8">
            <View className="gap-8">
              <ProfileLink member={member} />
              {/* 입점 신청은 웹 전용이라 누르는 동작 없이 알리기만 함 (005 research R13) */}
              <AppText tone="muted">호스트 입점 신청은 가치북 웹에서 할 수 있어요.</AppText>
            </View>
            <Button onPress={() => setAsking(true)}>로그아웃</Button>
          </View>
        )}
      </MemberOnly>
      <ConfirmDialog
        open={asking}
        title="로그아웃할까요?"
        body="다시 쓰려면 로그인해야 해요."
        confirmLabel="로그아웃"
        confirmVariant="primary"
        onConfirm={leave}
        onClose={() => setAsking(false)}
      />
    </Screen>
  );
}

/** 누르면 회원 정보 수정(C-18)으로 가는 줄 */
function ProfileLink({ member }: { member: MyInfo }) {
  const router = useRouter();
  const colors = useColors();
  const phone = formatPhone(member.phone);
  return (
    <Pressable
      accessibilityRole="link"
      accessibilityLabel={`${member.name}, ${member.email}, ${phone}`}
      accessibilityHint="회원 정보 수정으로 이동"
      onPress={() => router.push('/me/edit')}
      className="flex-row items-center gap-3"
    >
      <View className="size-14 items-center justify-center rounded-pill bg-category-4">
        <UserRound color={colors.text} size={24} />
      </View>
      <View className="flex-1">
        <AppText variant="title">{member.name}</AppText>
        <AppText variant="caption" tone="muted">
          {member.email}
        </AppText>
        <AppText variant="caption" tone="muted">
          {phone}
        </AppText>
      </View>
      <ChevronRight color={colors.textMuted} size={20} />
    </Pressable>
  );
}
