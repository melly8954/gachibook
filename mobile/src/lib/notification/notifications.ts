import type { components } from '@gachibook/api-types';
import { errorKind } from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useRouter, type Href } from 'expo-router';
import { useCallback } from 'react';
import { Linking } from 'react-native';

import { useToast } from '@/components/feedback/Toast';
import { apiFetch } from '@/lib/api/client';

import { isHostPath, openTarget } from './openTarget';

export type NotificationItem = components['schemas']['NotificationItem'];
type UnreadCount = components['schemas']['UnreadCount'];

/** 앱에는 손님 알림함만 있다 (009 screens 1장) */
export const NOTIFICATIONS_API = '/api/notifications';
const UNREAD_KEY = [`${NOTIFICATIONS_API}/unread-count`];

/** 로그인이 끝났으면 null이다. 누구나 여는 화면이 숫자 때문에 로그인 화면으로 옮겨 가지 않게 한다 */
async function readUnread(): Promise<number | null> {
  try {
    return (await apiFetch<UnreadCount>(UNREAD_KEY[0])).count;
  } catch (error) {
    if (errorKind(error) === 'login') {
      return null;
    }
    throw error;
  }
}

/** 안 읽은 수. 모르면 0이다. 읽는 일은 `active`를 넘긴 한 곳(NotificationStream)만 한다 */
export function useUnreadCount(active = false) {
  const { data, refetch } = useQuery({ queryKey: UNREAD_KEY, queryFn: readUnread, enabled: active });
  return { count: data ?? 0, refetch };
}

/** 서버가 알려 준 안 읽은 수로 바꾸는 함수. 늦게 온 옛 숫자가 덮지 않게 읽던 요청은 그만둔다 */
export function useSetUnreadCount() {
  const queryClient = useQueryClient();
  return useCallback(
    (count: number) => {
      void queryClient.cancelQueries({ queryKey: UNREAD_KEY });
      queryClient.setQueryData(UNREAD_KEY, count);
    },
    [queryClient],
  );
}

/** 보고 있는 알림함의 목록을 새로 읽는 함수 */
export function useReloadNotifications() {
  const queryClient = useQueryClient();
  return useCallback(() => queryClient.invalidateQueries({ queryKey: [NOTIFICATIONS_API] }), [queryClient]);
}

/** `lastId`까지 모두 읽음으로 바꾸는 함수. 누르는 사이 온 알림은 안 읽음으로 남는다 (009 research R13) */
export function useReadAll() {
  const setUnreadCount = useSetUnreadCount();
  const reload = useReloadNotifications();
  return async (lastId: number) => {
    const { count } = await apiFetch<UnreadCount>(`${NOTIFICATIONS_API}/read-all`, { method: 'POST', json: { lastId } });
    setUnreadCount(count);
    await reload();
  };
}

/** 알림 하나를 읽음으로 바꾸는 함수. 실패해도 안 읽음으로 남을 뿐이라 알리지 않는다 (009 screens 2장) */
export function useReadNotification() {
  const setUnreadCount = useSetUnreadCount();
  const reload = useReloadNotifications();
  return useCallback(
    async (id: number) => {
      try {
        const { count } = await apiFetch<UnreadCount>(`${NOTIFICATIONS_API}/${id}/read`, { method: 'POST' });
        setUnreadCount(count);
        await reload();
      } catch {
        // 안 읽음으로 남을 뿐임
      }
    },
    [reload, setUnreadCount],
  );
}

/** 알림의 연결 대상을 여는 함수. 앱에 없는 화면은 휴대폰 브라우저로 연다 */
export function useOpenTarget() {
  const router = useRouter();
  const toast = useToast();
  return useCallback(
    (id: number, path: string) => {
      const target = openTarget(path, id);
      if (target?.kind === 'app') {
        // 보던 화면 위에 열어 적던 내용이 남게 함
        router.push(target.path as Href);
      } else if (target) {
        Linking.openURL(target.url).catch(() => toast.error('웹 브라우저를 열지 못했어요.'));
      }
    },
    [router, toast],
  );
}

/** 알림을 읽음으로 바꾸면서 응답을 기다리지 않고 연결 대상을 여는 함수 (009 screens 2장) */
export function useOpenNotification() {
  const read = useReadNotification();
  const go = useOpenTarget();
  return useCallback(
    (id: number, path: string) => {
      // 호스트 알림은 앱에 알림함이 없어, 여는 웹이 읽음으로 바꿈
      if (!isHostPath(path)) {
        void read(id);
      }
      go(id, path);
    },
    [read, go],
  );
}
