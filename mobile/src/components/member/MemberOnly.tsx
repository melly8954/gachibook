import { useIsFocused, usePathname, useRouter } from 'expo-router';
import { useEffect } from 'react';

import { QueryView } from '@/components/list/QueryView';
import { useLoginRedirect } from '@/lib/api/ApiProvider';
import { useMember, type MyInfo } from '@/lib/member/session';

type MemberOnlyProps = {
  /** 수정 양식처럼 서버에서 다시 받은 뒤에 보여야 하는지 */
  fresh?: boolean;
  /** 내용이 스스로 스크롤과 여백을 갖는 화면인지 */
  padded?: boolean;
  /** 로그인한 뒤 돌아올 경로. 고른 값을 경로에 담는 화면이 넘긴다. 없으면 지금 경로다 */
  next?: string;
  /** 로그아웃이나 탈퇴로 이 화면을 떠나는 중. 로그인 화면으로 보내지 않는다 */
  leaving?: boolean;
  children: (member: MyInfo) => React.ReactNode;
};

/** 회원만 여는 화면. 로그인하지 않았으면 로그인 화면으로 보낸다 (001 FR-023) */
export function MemberOnly({ fresh, padded, next, leaving = false, children }: MemberOnlyProps) {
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
      openLogin(next ?? path);
    }
  }, [needsLogin, openLogin, next, path, router]);

  return (
    <QueryView query={query} fresh={fresh} padded={padded}>
      {(member) => (member && !leaving ? children(member) : null)}
    </QueryView>
  );
}
