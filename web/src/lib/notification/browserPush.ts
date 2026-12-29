import type { components } from '@gachibook/api-types';

import { apiFetch } from '@/lib/api/client';

export type PushArea = 'customer' | 'host';
type DeviceForm = components['schemas']['BrowserSubscriptionForm'];

/** 서비스 워커의 범위와 등록 API. 구독이 나뉘어 한쪽만 켤 수 있다 (009 research R8) */
const PUSH_AREAS = {
  customer: { scope: '/', api: '/api/notification-devices/browser' },
  host: { scope: '/host', api: '/api/host/notification-devices/browser' },
} as const satisfies Record<PushArea, { scope: string; api: string }>;
const ALL_AREAS: PushArea[] = ['customer', 'host'];

const ownerKey = (area: PushArea) => `gachibook.browserPush.${area}`;

/** 브라우저 이름이 아니라 기능과 HTTPS 여부로 판단한다 (009 research R8) */
export const isPushSupported = () =>
  window.isSecureContext && 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;

/** 이 브라우저에서 알림을 켠 회원의 번호. 켜지 않았거나 저장이 막혀 있으면 null이다 */
function readOwner(area: PushArea): number | null {
  try {
    const owner = localStorage.getItem(ownerKey(area));
    return owner === null ? null : Number(owner);
  } catch {
    return null;
  }
}

function saveOwner(area: PushArea, memberId: number | null) {
  try {
    if (memberId === null) {
      localStorage.removeItem(ownerKey(area));
    } else {
      localStorage.setItem(ownerKey(area), String(memberId));
    }
  } catch {
    // 저장이 막힌 브라우저는 다음에 열 때 꺼진 것으로 보임
  }
}

async function findSubscription(area: PushArea): Promise<PushSubscription | null> {
  // 범위 '/'가 '/host'도 품으므로 주소로 찾지 않고 범위가 정확히 같은 등록만 봄 (009 research R8)
  const scope = new URL(PUSH_AREAS[area].scope, window.location.origin).href;
  const found = (await navigator.serviceWorker.getRegistrations()).find((each) => each.scope === scope);
  return (await found?.pushManager.getSubscription()) ?? null;
}

/** 이 회원이 이 영역의 브라우저 알림을 켜 두었는지 */
export async function isPushOn(area: PushArea, memberId: number): Promise<boolean> {
  return Notification.permission === 'granted' && readOwner(area) === memberId && (await findSubscription(area)) !== null;
}

async function register(area: PushArea, subscription: PushSubscription): Promise<void> {
  const { endpoint, keys } = subscription.toJSON();
  const json = { endpoint, p256dh: keys?.p256dh, auth: keys?.auth } as DeviceForm;
  await apiFetch(PUSH_AREAS[area].api, { method: 'PUT', json });
}

/** 허용을 묻고 이 영역의 브라우저 알림을 켠다. 허용하지 않았으면 그 상태를 돌려준다 (009 FR-008) */
export async function turnOnPush(area: PushArea, memberId: number, publicKey: string): Promise<NotificationPermission> {
  const permission = await Notification.requestPermission();
  if (permission !== 'granted') {
    return permission;
  }
  const registration = await navigator.serviceWorker.register('/sw.js', { scope: PUSH_AREAS[area].scope });
  await activated(registration);
  // 앞서 켠 사람이나 바뀌기 전 공개 키의 구독을 이어 쓰지 않음
  await (await registration.pushManager.getSubscription())?.unsubscribe();
  const subscription = await registration.pushManager.subscribe({
    userVisibleOnly: true,
    applicationServerKey: publicKey,
  });
  await register(area, subscription);
  saveOwner(area, memberId);
  return permission;
}

/** 막 등록한 서비스 워커는 켜지기 전이라 구독할 수 없음 */
function activated(registration: ServiceWorkerRegistration): Promise<void> {
  const worker = registration.installing ?? registration.waiting ?? registration.active;
  if (!worker || worker.state === 'activated') {
    return Promise.resolve();
  }
  return new Promise((resolve, reject) => {
    worker.addEventListener('statechange', () => {
      if (worker.state === 'activated') {
        resolve();
      } else if (worker.state === 'redundant') {
        reject(new Error('서비스 워커를 켜지 못함'));
      }
    });
  });
}

/** 이 브라우저에서 이 영역의 알림을 끈다. 서버의 기기는 다음에 보낼 때 지워진다 (009 research R8) */
export async function turnOffPush(area: PushArea): Promise<void> {
  saveOwner(area, null);
  await (await findSubscription(area))?.unsubscribe();
}

/**
 * 화면을 처음 열 때, 켜 둔 회원이면 지금 로그인에 다시 등록하고 다른 회원이면 구독을 없앤다 (009 research R5)
 *
 * 켠 적이 없으면 회원을 읽지 않는다. 실패하면 다음에 열 때 다시 한다.
 */
export async function syncBrowserPush(area: PushArea, readMemberId: () => Promise<number | null>): Promise<void> {
  if (!isPushSupported() || ALL_AREAS.every((each) => readOwner(each) === null)) {
    return;
  }
  try {
    const memberId = await readMemberId();
    if (memberId === null) {
      return;
    }
    // 앞사람의 로그인이 서버에 남아 있으면 계속 올 수 있어 다른 영역의 구독도 없앰
    const others = ALL_AREAS.filter((each) => ![null, memberId].includes(readOwner(each)));
    await Promise.all(others.map(turnOffPush));
    const subscription = (await isPushOn(area, memberId)) && (await findSubscription(area));
    if (subscription) {
      await register(area, subscription);
    }
  } catch {
    // 화면을 쓰는 데 영향이 없음
  }
}

/** 로그아웃할 때 두 영역의 구독과 켠 회원 번호를 없앤다 (009 research R5) */
export async function forgetBrowserPush(): Promise<void> {
  if (!isPushSupported()) {
    return;
  }
  await Promise.allSettled(ALL_AREAS.map(turnOffPush));
}
