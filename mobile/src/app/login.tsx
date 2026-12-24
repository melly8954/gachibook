import { Screen } from '@/components/layout/Screen';
import { AppText } from '@/components/ui/AppText';

// TODO: 로그인 화면 내용. 로그인에 성공하면 불러온 데이터를 비우고(queryClient.resetQueries) next로 돌아간다 (specs/004-member-account)
export default function LoginScreen() {
  return (
    <Screen title="로그인">
      <AppText tone="muted">로그인 화면을 준비하고 있어요.</AppText>
    </Screen>
  );
}
