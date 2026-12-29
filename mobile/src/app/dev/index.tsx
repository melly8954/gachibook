import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';
import { Forbidden } from '@/components/error/Forbidden';
import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { useToast } from '@/components/feedback/Toast';
import { Screen } from '@/components/layout/Screen';
import { ThemePicker } from '@/components/theme/ThemePicker';
import { AppText } from '@/components/ui/AppText';
import { Button } from '@/components/ui/Button';

export default function DevScreen() {
  const router = useRouter();
  const toast = useToast();
  const [asking, setAsking] = useState(false);
  const [forbidden, setForbidden] = useState(false);

  if (forbidden) {
    return (
      <Screen>
        <Forbidden />
      </Screen>
    );
  }
  return (
    <Screen title="공통 부품 확인">
      <View className="gap-6">
        <View className="gap-2">
          <AppText variant="subtitle">화면</AppText>
          <Button onPress={() => router.push('/dev/data')}>서버에서 불러오기 (E-03)</Button>
          <Button onPress={() => router.push('/dev/list')}>이어 불러오는 목록</Button>
          <Button onPress={() => router.push('/dev/form')}>양식</Button>
          <Button onPress={() => router.push('/dev/login-needed?people=2')}>로그인이 필요한 화면</Button>
          <Button onPress={() => router.push('/no-such-screen' as '/')}>없는 화면 (E-01)</Button>
          <Button onPress={() => setForbidden(true)}>권한 없음 (E-02)</Button>
        </View>
        <View className="gap-2">
          <AppText variant="subtitle">안내</AppText>
          <Button onPress={() => toast.success('예약을 신청했어요.')}>성공 안내</Button>
          <Button onPress={() => toast.error('정원이 찼어요. 다른 일정을 골라 주세요.')}>실패 안내</Button>
          <Button onPress={() => setAsking(true)}>확인 창</Button>
        </View>
        <View className="gap-2">
          <AppText variant="subtitle">버튼</AppText>
          <Button variant="primary">예약 신청</Button>
          <Button variant="primary" loading>
            예약 신청
          </Button>
          <Button disabled>누를 수 없음</Button>
          <Button variant="text">더 보기</Button>
        </View>
        <View className="gap-2">
          <AppText variant="subtitle">상태와 사진</AppText>
          <View className="flex-row flex-wrap gap-2">
            <StatusBadge tone="yellow" label="확정을 기다려요" />
            <StatusBadge tone="green" label="예약됐어요" />
            <StatusBadge tone="blue" label="다녀왔어요" />
            <StatusBadge tone="gray" label="거절됐어요" />
          </View>
          <View className="flex-row gap-2">
            {[0, 1, 2, 3, 4, 5].map((order) => (
              <Photo key={order} src={null} alt="대표 사진" categoryOrder={order} className="h-16 flex-1 rounded-control" />
            ))}
          </View>
        </View>
        <View className="gap-2">
          <AppText variant="subtitle">화면 모드</AppText>
          <ThemePicker />
        </View>
      </View>
      <ConfirmDialog
        open={asking}
        title="예약을 취소할까요?"
        body="주말 도자기 원데이 클래스 예약이 취소돼요. 되돌릴 수 없어요."
        confirmLabel="예약 취소"
        onConfirm={() => {
          setAsking(false);
          toast.success('예약을 취소했어요.');
        }}
        onClose={() => setAsking(false)}
      />
    </Screen>
  );
}
