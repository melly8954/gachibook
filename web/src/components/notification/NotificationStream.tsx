'use client';

import { openNotificationStream } from '@gachibook/shared';
import { useQueryClient } from '@tanstack/react-query';
import { usePathname } from 'next/navigation';
import { useEffect, useRef } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { LOGIN_QUERY_KEY } from '@/lib/api/ApiProvider';
import { refreshInBackground } from '@/lib/api/client';
import { useArea } from '@/lib/area/AreaProvider';
import { readMember } from '@/lib/member/session';
import { syncBrowserPush } from '@/lib/notification/browserPush';
import {
  notificationHash,
  takeNotificationHash,
  useInbox,
  useReadNotification,
  useReloadNotifications,
  useSetUnreadCount,
  useUnreadCount,
} from '@/lib/notification/notifications';

/**
 * 로그인한 동안 새 알림을 받아 안내하고 안 읽은 수를 맞춘다 (009 FR-006)
 *
 * 영역의 뼈대에 하나만 둔다. 로그인하지 않았으면 그리지 않는다.
 *
 * @param memberId 회원이 바뀌면 다시 연결하는 기준. 회원 번호를 모르는 호스트 센터는 넘기지 않는다
 */
export function NotificationStream({ memberId }: { memberId?: number }) {
  const { area } = useArea();
  const pathname = usePathname();
  const queryClient = useQueryClient();
  const toast = useToast();
  const { api } = useInbox();
  const { refetch } = useUnreadCount(true);
  const setUnreadCount = useSetUnreadCount();
  const reload = useReloadNotifications();
  const read = useReadNotification();

  // 실시간 연결이 끊긴 동안에도 화면을 옮기면 숫자가 맞게 함 (009 research R9)
  const readAt = useRef(pathname);
  useEffect(() => {
    const id = takeNotificationHash();
    if (id !== null) {
      void read(id);
    }
    if (readAt.current !== pathname) {
      readAt.current = pathname;
      void refetch();
    }
  }, [pathname, read, refetch]);

  useEffect(() => {
    const readMemberId = async () => memberId ?? (await readMember())?.id ?? null;
    void syncBrowserPush(area === 'host' ? 'host' : 'customer', readMemberId);
  }, [area, memberId]);

  useEffect(() => {
    let close: (() => void) | null = null;
    let loginEnded = false;
    let gone = false;

    const open = () => {
      close ??= openNotificationStream({
        connect: (signal) =>
          fetch(`${api}/stream`, { signal, cache: 'no-store', headers: { Accept: 'text/event-stream' } }),
        refresh: refreshInBackground,
        onConnected: setUnreadCount,
        onNotification: ({ id, message, targetPath, count }) => {
          setUnreadCount(count);
          void reload();
          toast.arrived(message, { href: targetPath, hash: notificationHash(id), onOpen: () => void read(id) });
        },
        onEnd: () => {
          close = null;
          loginEnded = true;
        },
      });
    };
    const isVisible = () => document.visibilityState === 'visible';
    const update = async () => {
      if (!isVisible()) {
        close?.();
        close = null;
        return;
      }
      if (loginEnded) {
        // 다른 탭에서 다시 로그인했을 수 있음. 실패하면 다음에 돌아올 때 다시 확인
        const member = await readMember().catch(() => null);
        if (!member || gone) {
          return;
        }
        loginEnded = false;
        queryClient.setQueryData(LOGIN_QUERY_KEY, member);
        if (!isVisible()) {
          return;
        }
      }
      open();
    };
    // 창을 나란히 두면 탭이 가려지지 않아, 로그인이 끝난 뒤에는 창에 돌아올 때도 확인
    const onFocus = () => {
      if (loginEnded) {
        void update();
      }
    };

    void update();
    document.addEventListener('visibilitychange', update);
    window.addEventListener('focus', onFocus);
    return () => {
      gone = true;
      close?.();
      document.removeEventListener('visibilitychange', update);
      window.removeEventListener('focus', onFocus);
    };
  }, [api, memberId, queryClient, read, reload, setUnreadCount, toast]);

  return null;
}
