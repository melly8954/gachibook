import { useIsFocused, usePathname, useRouter } from 'expo-router';
import { useEffect } from 'react';

import { QueryView } from '@/components/list/QueryView';
import { useLoginRedirect } from '@/lib/api/ApiProvider';
import { useMember, type MyInfo } from '@/lib/member/session';

type MemberOnlyProps = {
  /** 수정 양식처럼 서버에서 다시 받은 뒤에 보여야 하는지 */
  fresh?: boolean;
  /** 로그아웃이나 탈퇴로 이 화면을 떠나는 중. 로그인 화면으로 보내지 않는다 */
  leaving?: boolean;
  children: (member: MyInfo) => React.ReactNode;
};

/** 회원만 여는 화면. 로그인하지 않았으면 로그인 화면으로 보낸다 (001 FR-023) */
export function MemberOnly({ fresh, leaving = false, children }: MemberOnlyProps) {
  const router = useRouter();
  const path = usePathname();
  const isFocused = useIsFocused();
  const { openLogin } = useLoginRedirect();
  const query = useMember();
  const needsLogin = isFocused && !leaving && query.data === null && !query.isFetching;

  useEffect(() => {
    if (needsLogin) {
      // 로그인 화면에서 뒤로 갔을 때 이 화면이 로그인 화면을 다시 열지 않게 홈 위에 엶
      router.dismissTo('/');
      openLogin(path);
    }
  }, [needsLogin, openLogin, path, router]);

  return (
    <QueryView query={query} fresh={fresh}>
      {(member) => (member && !leaving ? children(member) : null)}
    </QueryView>
  );
}
