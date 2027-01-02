'use client';

import { useQuery } from '@tanstack/react-query';
import { ExternalLink, LogOut, UserRound } from 'lucide-react';

import { Photo } from '@/components/display/Photo';
import { ManageAccountMenu } from '@/components/layout/ManageAccountMenu';
import { useLogout } from '@/components/member/LogoutProvider';
import { AREAS } from '@/lib/area/area';
import { PROFILE_API, readProfile } from '@/lib/host/profile';
import type { MyHost } from '@/lib/host/session';

/** 왼쪽 메뉴 맨 아래의 계정 버튼 (005 H-02, ui-design 6장) */
export function HostAccount({ host }: { host: MyHost }) {
  const logout = useLogout();
  // 설정(H-09)에서 사진을 바꾸면 바로 따라 바뀌게 같은 데이터를 봄
  const { data: profile } = useQuery({ queryKey: [PROFILE_API], queryFn: readProfile });
  return (
    <ManageAccountMenu
      name={host.activityName}
      image={
        <Photo
          src={profile?.profileImage?.url}
          alt=""
          icon={UserRound}
          className="size-8 shrink-0 rounded-pill"
        />
      }
      items={[
        { label: '손님 화면으로', icon: ExternalLink, href: AREAS.customer.home },
        { label: '로그아웃', icon: LogOut, onSelect: logout.ask },
      ]}
    />
  );
}
