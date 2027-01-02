'use client';

import { errorKind } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { Bell, CalendarCheck, House, LayoutGrid, Megaphone, Settings } from 'lucide-react';
import { createContext, useContext } from 'react';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { Forbidden } from '@/components/error/Forbidden';
import { SaveBarArea } from '@/components/form/SaveBar';
import { ManageFrame, type MenuGroup } from '@/components/layout/ManageFrame';
import { Skeleton } from '@/components/list/Skeleton';
import { LogoutProvider } from '@/components/member/LogoutProvider';
import { UnreadMenuCount } from '@/components/notification/NotificationBell';
import { NotificationStream } from '@/components/notification/NotificationStream';
import { AREAS } from '@/lib/area/area';
import { HOST_BOOKINGS_PATH } from '@/lib/host/bookings';
import { PROGRAMS_PATH } from '@/lib/host/programs';
import { HOST_QUERY_KEY, readHost, type MyHost } from '@/lib/host/session';
import { HOST_NOTIFICATIONS_PATH } from '@/lib/notification/notifications';

import { HostAccount } from './HostAccount';
import { SuspensionNotice } from './SuspensionNotice';

const menuOf = (host: MyHost | null | undefined): MenuGroup[] => [
  {
    items: [
      { href: '/host', label: '첫 화면', icon: House },
      { href: PROGRAMS_PATH, label: '프로그램 관리', icon: LayoutGrid },
      { href: HOST_BOOKINGS_PATH, label: '예약 관리', icon: CalendarCheck },
      { href: '/host/notices', label: '공지', icon: Megaphone },
      { href: '/host/profile', label: '설정', icon: Settings },
      // 호스트인지 확인하기 전에는 건수를 부르지 않음
      { href: HOST_NOTIFICATIONS_PATH, label: '알림함', icon: Bell, count: host && <UnreadMenuCount /> },
    ],
  },
];

const HostContext = createContext<MyHost | null>(null);

/** 호스트 센터를 보고 있는 호스트. 확인하기 전이면 null이다 */
export const useMyHost = () => useContext(HostContext);

/** 메뉴와 호스트 확인이 있는 호스트 센터의 뼈대 (005 screens 1·2장) */
export function HostCenter({ children }: { children: React.ReactNode }) {
  const { data, error, isFetchedAfterMount, refetch } = useQuery({ queryKey: HOST_QUERY_KEY, queryFn: readHost });
  // 로그아웃한 뒤 뒤로 가기로 돌아왔을 때 전에 받아 둔 이름이 보이지 않게 함
  const host = isFetchedAfterMount ? data : undefined;

  return (
    // 로그인이 하나라 손님 화면도 함께 끝남
    <LogoutProvider next={AREAS.host.login} notice="손님 화면도 함께 로그아웃돼요.">
      <ManageFrame menu={menuOf(host)} account={host && <HostAccount host={host} />}>
        {host && <NotificationStream />}
        {host === null && <Forbidden />}
        {host === undefined &&
          (error && errorKind(error) !== 'login' ? (
            <ErrorScreen error={error} onRetry={() => void refetch()} />
          ) : (
            <Skeleton />
          ))}
        {host?.suspension && <SuspensionNotice suspension={host.suspension} />}
        {/* 없는 주소가 404로 응답하고 화면의 데이터도 함께 불러오게, 확인하는 동안에도 가려 둔 채 그림 */}
        {host !== null && (
          <div hidden={!host} className="flex flex-1 flex-col">
            <HostContext value={host ?? null}>
              <SaveBarArea>{children}</SaveBarArea>
            </HostContext>
          </div>
        )}
      </ManageFrame>
    </LogoutProvider>
  );
}
