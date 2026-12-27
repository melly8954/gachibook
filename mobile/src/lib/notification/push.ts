import AsyncStorage from '@react-native-async-storage/async-storage';
import { isRunningInExpoGo } from 'expo';
import type * as Notifications from 'expo-notifications';

import { apiFetch } from '@/lib/api/client';
import { config } from '@/lib/config';
import { readTokens } from '@/lib/member/tokenStore';

import { isFirstArrival } from './arrivals';
import { isHostPath } from './openTarget';

const ASKED_KEY = 'gb_push_asked';
const RELEASE_KEY = 'gb_push_release';
/** app.config.ts의 `defaultChannel`과 같은 이름 */
const CHANNEL = 'default';
const RETRY_MS = 30_000;

export type ArrivedPush = { id: number; path: string; message: string };

/** 등록을 마친 로그인의 갱신 토큰 */
let registeredFor: string | null = null;
let working: Promise<void> = Promise.resolve();
let retry: ReturnType<typeof setTimeout> | undefined;

/** Android의 Expo Go는 불러오기만 해도 경고하고 원격 푸시도 받지 못해, 개발 빌드에서만 불러온다 (009 research R7) */
function load(): typeof Notifications | null {
  if (isRunningInExpoGo() || !config.expoProjectId) {
    return null;
  }
  // eslint-disable-next-line @typescript-eslint/no-require-imports -- 위 조건일 때만 불러와야 함
  return require('expo-notifications') as typeof Notifications;
}

/** 이 기기의 푸시 등록을 지금 로그인에 맞춘다. 끝내지 못하면 잠시 뒤와 앱으로 돌아올 때 이어서 한다 */
export function syncPush(): Promise<void> {
  const notifications = load();
  if (!notifications) {
    return Promise.resolve();
  }
  // 등록과 해제가 겹치면 로그아웃한 뒤에 등록이 남을 수 있어 차례로 함
  working = working.then(async () => {
    clearTimeout(retry);
    try {
      await finishRelease(notifications);
      await register(notifications);
    } catch (error) {
      console.warn('푸시 등록을 맞추지 못함', error instanceof Error ? error.name : '');
      retry = setTimeout(() => void syncPush(), RETRY_MS);
    }
  });
  return working;
}

/**
 * 로그아웃한 기기의 푸시 등록 해제
 *
 * 서버에 닿지 않은 로그아웃은 서버에 로그인이 남으므로 기기에서 끊는다. 앱이 꺼져도 이어서 하게 표시를 먼저 남긴다 (009 research R5).
 */
export async function releasePush(): Promise<void> {
  if (!load()) {
    return;
  }
  registeredFor = null;
  await AsyncStorage.setItem(RELEASE_KEY, '1').catch(() => undefined);
  await syncPush();
}

async function finishRelease(notifications: typeof Notifications) {
  if ((await AsyncStorage.getItem(RELEASE_KEY)) === null) {
    return;
  }
  // 켜 두면 앱을 다시 열 때 라이브러리가 새 기기 토큰을 Expo에 올려 끊은 등록이 되살아남
  await notifications.setAutoServerRegistrationEnabledAsync(false);
  await notifications.unregisterForNotificationsAsync();
  await AsyncStorage.removeItem(RELEASE_KEY);
}

async function register(notifications: typeof Notifications) {
  const login = (await readTokens())?.refreshToken;
  if (login === undefined || login === registeredFor || !(await isAllowed(notifications))) {
    return;
  }
  const { data: token } = await notifications.getExpoPushTokenAsync({ projectId: config.expoProjectId });
  // 기다리는 동안 로그인이 바뀌었으면 그 로그인의 차례에 등록함
  if ((await readTokens())?.refreshToken !== login) {
    return;
  }
  await apiFetch('/api/notification-devices/app', { method: 'PUT', json: { token } });
  registeredFor = login;
}

async function isAllowed(notifications: typeof Notifications): Promise<boolean> {
  const { granted, status } = await notifications.getPermissionsAsync();
  const canAsk = status === 'undetermined' && (await AsyncStorage.getItem(ASKED_KEY)) === null;
  if (!granted && !canAsk) {
    return false;
  }
  // Android 13 이상은 채널이 있어야 권한 창이 뜸
  await notifications.setNotificationChannelAsync(CHANNEL, {
    name: '알림',
    importance: notifications.AndroidImportance.HIGH,
  });
  if (granted) {
    return true;
  }
  const answer = await notifications.requestPermissionsAsync();
  await AsyncStorage.setItem(ASKED_KEY, '1');
  return answer.granted;
}

/** 앱을 보는 중에 온 푸시의 처리. 손님 알림은 시스템 알림 대신 `onArrive`로 넘긴다 (009 research R7) */
export function handlePushWhileOpen(onArrive: (push: ArrivedPush) => void): void {
  load()?.setNotificationHandler({
    handleNotification: async (notification) => {
      const push = toPush(notification);
      // 등록을 해제하기 전에 온 앞사람의 알림을 보이지 않게 함
      const loggedIn = (await readTokens()) !== null;
      const inApp = push !== null && !isHostPath(push.path);
      if (loggedIn && inApp && isFirstArrival(push.id)) {
        onArrive(push);
      }
      const show = loggedIn && !inApp;
      return { shouldShowBanner: show, shouldShowList: show, shouldPlaySound: show, shouldSetBadge: false };
    },
  });
}

const opened = new Set<number>();

/** 푸시를 눌러 앱을 열었을 때의 처리. 꺼진 앱을 연 푸시도 넘기고, 듣기를 그만두는 함수를 돌려준다 */
export function handlePushTap(onOpen: (push: ArrivedPush) => void): () => void {
  const notifications = load();
  if (!notifications) {
    return () => undefined;
  }
  const open = (response: Notifications.NotificationResponse | null) => {
    const push = response && toPush(response.notification);
    // 앱을 연 푸시는 듣는 쪽에도 다시 올 수 있음
    if (push && !opened.has(push.id)) {
      opened.add(push.id);
      notifications.clearLastNotificationResponse();
      onOpen(push);
    }
  };
  open(notifications.getLastNotificationResponse());
  const subscription = notifications.addNotificationResponseReceivedListener(open);
  return () => subscription.remove();
}

function toPush({ request: { content } }: Notifications.Notification): ArrivedPush | null {
  const { notificationId, path } = content.data ?? {};
  return typeof notificationId === 'number' && typeof path === 'string'
    ? { id: notificationId, path, message: content.body ?? '' }
    : null;
}
