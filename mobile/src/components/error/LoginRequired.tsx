import UserRound from 'lucide-react-native/icons/user-round';

import { EmptyState } from '@/components/list/EmptyState';
import { Button } from '@/components/ui/Button';
import { useLoginRedirect } from '@/lib/api/ApiProvider';

/** 로그인하지 않고 돌아온 화면의 안내. 로그인 화면은 이 위에 이미 한 번 열렸다 */
export function LoginRequired() {
  const { openLogin } = useLoginRedirect();
  return (
    <EmptyState
      icon={UserRound}
      message="로그인하면 볼 수 있어요."
      action={
        <Button variant="primary" onPress={() => openLogin()}>
          로그인
        </Button>
      }
    />
  );
}
