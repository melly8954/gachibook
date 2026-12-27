import type { components } from '@gachibook/api-types';
import { errorKind } from '@gachibook/shared';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';

import { apiFetch } from '@/lib/api/client';
import { useArea } from '@/lib/area/AreaProvider';

export type NotificationItem = components['schemas']['NotificationItem'];
type UnreadCount = components['schemas']['UnreadCount'];

/** 손님 웹과 호스트 센터의 알림함. 서로의 알림은 보이지 않는다 (009 FR-004) */
const INBOXES = {
  customer: { api: '/api/notifications', path: '/notifications' },
  host: { api: '/api/host/notifications', path: '/host/notifications' },
} as const;

export const HOST_NOTIFICATIONS_PATH = INBOXES.host.path;

/** 지금 영역의 알림함 */
export function useInbox() {
  const { area } = useArea();
  return INBOXES[area === 'host' ? 'host' : 'customer'];
}

const unreadKey = (api: string) => [`${api}/unread-count`];

/** 로그인이 끝났으면 null이다. 누구나 여는 화면이 숫자 때문에 로그인 화면으로 옮겨 가지 않게 한다 */
async function readUnread(api: string): Promise<number | null> {
  try {
    return (await apiFetch<UnreadCount>(`${api}/unread-count`)).count;
  } catch (error) {
    if (errorKind(error) === 'login') {
      return null;
    }
    throw error;
  }
}

/**
 * 안 읽은 수. 모르면 0이다
 *
 * 숫자를 보이는 곳이 여럿이라, 읽는 일은 `active`를 넘긴 한 곳(NotificationStream)만 한다.
 */
export function useUnreadCount(active = false) {
  const { api } = useInbox();
  const { data, refetch } = useQuery({ queryKey: unreadKey(api), queryFn: () => readUnread(api), enabled: active });
  return { count: data ?? 0, refetch };
}

/** 서버가 알려 준 안 읽은 수로 바꾸는 함수. 늦게 온 옛 숫자가 덮지 않게 읽던 요청은 그만둔다 */
export function useSetUnreadCount() {
  const { api } = useInbox();
  const queryClient = useQueryClient();
  return useCallback(
    (count: number) => {
      void queryClient.cancelQueries({ queryKey: unreadKey(api) });
      queryClient.setQueryData(unreadKey(api), count);
    },
    [api, queryClient],
  );
}

/** 보고 있는 알림함의 목록을 새로 읽는 함수 */
export function useReloadNotifications() {
  const { api } = useInbox();
  const queryClient = useQueryClient();
  return useCallback(() => queryClient.invalidateQueries({ queryKey: [api] }), [api, queryClient]);
}

/** 알림 하나를 읽음으로 바꾸는 함수. 실패해도 이동에는 영향이 없어 알리지 않는다 (009 screens 2장) */
export function useReadNotification() {
  const { api } = useInbox();
  const setUnreadCount = useSetUnreadCount();
  const reload = useReloadNotifications();
  return useCallback(
    async (id: number) => {
      try {
        // 다른 영역으로 옮기면 화면을 새로 불러오므로 그 뒤에도 요청이 이어지게 함
        const { count } = await apiFetch<UnreadCount>(`${api}/${id}/read`, { method: 'POST', keepalive: true });
        setUnreadCount(count);
        await reload();
      } catch {
        // 안 읽음으로 남을 뿐임
      }
    },
    [api, setUnreadCount, reload],
  );
}

/** `lastId`까지 모두 읽음으로 바꾸는 함수. 누르는 사이 온 알림은 안 읽음으로 남는다 (009 research R13) */
export function useReadAll() {
  const { api } = useInbox();
  const setUnreadCount = useSetUnreadCount();
  const reload = useReloadNotifications();
  return async (lastId: number) => {
    const { count } = await apiFetch<UnreadCount>(`${api}/read-all`, { method: 'POST', json: { lastId } });
    setUnreadCount(count);
    await reload();
  };
}

/** 푸시로 연 주소와 도착한 알림의 링크에 붙는 값. `#` 뒤는 서버와 접속 기록에 남지 않는다 (009 research R4) */
export const notificationHash = (id: number) => `#notification=${id}`;

/** 주소의 알림 번호를 꺼내고 주소에서 지운다 */
export function takeNotificationHash(): number | null {
  const { hash, pathname, search } = window.location;
  const id = /^#notification=(\d{1,15})$/.exec(hash)?.[1];
  if (!id) {
    return null;
  }
  window.history.replaceState(null, '', pathname + search);
  return Number(id);
}
