import { openNotificationStream } from '@gachibook/shared';
import { usePathname, useRootNavigationState } from 'expo-router';
import { useEffect, useRef } from 'react';
import { AppState } from 'react-native';

import { useToast } from '@/components/feedback/Toast';
import { openStream, refreshInBackground } from '@/lib/api/client';
import { subscribeLogin, useMember } from '@/lib/member/session';
import { isFirstArrival } from '@/lib/notification/arrivals';
import {
  NOTIFICATIONS_API,
  useOpenNotification,
  useReloadNotifications,
  useSetUnreadCount,
  useUnreadCount,
} from '@/lib/notification/notifications';
import { handlePushTap, handlePushWhileOpen, syncPush } from '@/lib/notification/push';

/** 앱이 켜져 있는 동안의 알림 처리. 앱의 뼈대에 하나만 둔다 (009 FR-001, FR-006) */
export function Notifications() {
  const { data: member } = useMember();
  const open = useOpenNotification();
  const toast = useToast();
  const reload = useReloadNotifications();
  const { refetch } = useUnreadCount();
  const navigationReady = useRootNavigationState()?.key !== undefined;

  // 로그인 전에도 앞사람의 등록 해제를 이어서 해야 함 (009 research R5)
  useEffect(() => {
    void syncPush();
    const stopLogin = subscribeLogin(() => void syncPush());
    const appState = AppState.addEventListener('change', (state) => state === 'active' && void syncPush());
    return () => {
      stopLogin();
      appState.remove();
    };
  }, []);

  useEffect(
    () =>
      handlePushWhileOpen(({ id, path, message }) => {
        toast.arrived(message, () => open(id, path));
        void refetch();
        void reload();
      }),
    [open, refetch, reload, toast],
  );

  useEffect(() => (navigationReady ? handlePushTap(({ id, path }) => open(id, path)) : undefined), [navigationReady, open]);

  return member ? <NotificationStream key={member.id} /> : null;
}

/** 로그인한 동안 새 알림을 받아 안내하고 안 읽은 수를 맞춘다. 앱이 앞에 있을 때만 연결한다 (009 research R9) */
function NotificationStream() {
  const pathname = usePathname();
  const toast = useToast();
  const open = useOpenNotification();
  const { refetch } = useUnreadCount(true);
  const setUnreadCount = useSetUnreadCount();
  const reload = useReloadNotifications();

  // 실시간 연결이 끊긴 동안에도 화면을 옮기면 숫자가 맞게 함
  const readAt = useRef(pathname);
  useEffect(() => {
    if (readAt.current !== pathname) {
      readAt.current = pathname;
      void refetch();
    }
  }, [pathname, refetch]);

  useEffect(() => {
    let close: (() => void) | null = null;
    const disconnect = () => {
      close?.();
      close = null;
    };
    const connect = () => {
      close ??= openNotificationStream({
        connect: (signal) => openStream(`${NOTIFICATIONS_API}/stream`, signal),
        refresh: refreshInBackground,
        onConnected: setUnreadCount,
        onNotification: ({ id, message, targetPath, count }) => {
          setUnreadCount(count);
          void reload();
          if (isFirstArrival(id)) {
            toast.arrived(message, () => open(id, targetPath));
          }
        },
        onEnd: () => (close = null),
      });
    };

    if (AppState.currentState !== 'background') {
      connect();
    }
    const appState = AppState.addEventListener('change', (state) => {
      if (state === 'active') {
        connect();
        void refetch();
      } else if (state === 'background') {
        disconnect();
      }
    });
    // 같은 회원이 다시 로그인하면 이 부품은 그대로라, 끝난 연결을 새 로그인으로 다시 이음
    const stopLogin = subscribeLogin(() => {
      disconnect();
      connect();
    });
    return () => {
      disconnect();
      appState.remove();
      stopLogin();
    };
  }, [open, refetch, reload, setUnreadCount, toast]);

  return null;
}
