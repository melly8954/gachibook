'use client';

import { errorKind } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { createContext, useContext } from 'react';

import { ErrorScreen } from '@/components/error/ErrorScreen';
import { Forbidden } from '@/components/error/Forbidden';
import { SaveBarArea } from '@/components/form/SaveBar';
import { ManageFrame, type MenuGroup } from '@/components/layout/ManageFrame';
import { Skeleton } from '@/components/list/Skeleton';
import { NotificationBell, UnreadMenuCount } from '@/components/notification/NotificationBell';
import { NotificationStream } from '@/components/notification/NotificationStream';
import { ButtonLink } from '@/components/ui/Button';
import { AREAS } from '@/lib/area/area';
import { HOST_BOOKINGS_PATH } from '@/lib/host/bookings';
import { HOST_QUERY_KEY, readHost, type MyHost } from '@/lib/host/session';
import { HOST_NOTIFICATIONS_PATH } from '@/lib/notification/notifications';

import { PendingBookingCount } from './PendingBookingCount';
import { SuspensionNotice } from './SuspensionNotice';

const menuOf = (host: MyHost | null | undefined): MenuGroup[] => [
  {
    items: [
      { href: '/host', label: '첫 화면' },
      { href: '/host/programs', label: '프로그램' },
      // 호스트인지 확인하기 전에는 건수를 부르지 않음
      { href: HOST_BOOKINGS_PATH, label: '예약', count: host && <PendingBookingCount /> },
      { href: '/host/notices', label: '공지' },
      { href: '/host/profile', label: '호스트 프로필' },
      { href: HOST_NOTIFICATIONS_PATH, label: '알림함', count: host && <UnreadMenuCount /> },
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
    <ManageFrame
      menu={menuOf(host)}
      topRight={
        <>
          {host && <p className="font-bold">{host.activityName}</p>}
          <ButtonLink href={AREAS.customer.home} variant="text">
            손님 화면으로
          </ButtonLink>
          {host && <NotificationBell />}
        </>
      }
    >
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
  );
}
