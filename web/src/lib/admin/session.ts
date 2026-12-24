import type { components } from '@gachibook/api-types';
import { errorKind, type ApiClientError } from '@gachibook/shared';

import { apiFetch } from '@/lib/api/client';
import { AREAS } from '@/lib/area/area';
import { safeNextPath } from '@/lib/auth/nextPath';

export type LoginStage = components['schemas']['LoginStageResponse']['stage'];
export type MyAccount = components['schemas']['MyAccount'];

/** 콘솔을 보고 있는 로그인. 단계가 ACTIVE일 때만 내 계정이 있다 */
export type OperatorLogin = { stage: LoginStage; account: MyAccount | null };

export const AUTH_API = '/api/admin/auth';
export const ACCOUNT_PATH = '/admin/account';

const STAGES: readonly string[] = [
  'OTP_REQUIRED',
  'PASSWORD_CHANGE_REQUIRED',
  'OTP_ENROLLMENT_REQUIRED',
  'ACTIVE',
] satisfies LoginStage[];

const MINUTE_MS = 60_000;
const NOTIFY_EVERY_MS = 5 * MINUTE_MS;
const IDLE_MS = 30 * MINUTE_MS;
const RECHECK_MS = MINUTE_MS;
const INPUT_EVENTS = ['keydown', 'pointerdown', 'pointermove', 'wheel'] as const;

export async function readStage(): Promise<LoginStage> {
  return (await apiFetch<{ stage: LoginStage }>(`${AUTH_API}/session`)).stage;
}

export async function readLogin(): Promise<OperatorLogin> {
  const stage = await readStage();
  return { stage, account: stage === 'ACTIVE' ? await apiFetch<MyAccount>('/api/admin/me') : null };
}

/** 단계에 맞는 화면의 주소. 원래 가려던 화면은 모든 단계를 지나는 동안 `next`로 들고 간다 (002 admin-screens 2장) */
export function stageUrl(stage: LoginStage, next: string | null): string {
  const target = safeNextPath(next, 'admin');
  if (stage === 'ACTIVE') {
    return target;
  }
  const path = stage === 'PASSWORD_CHANGE_REQUIRED' ? ACCOUNT_PATH : AREAS.admin.login;
  return target === AREAS.admin.home ? path : `${path}?next=${encodeURIComponent(target)}`;
}

/** 필요한 단계가 아니라는 409에 담긴 지금 단계. 다른 오류면 null (002 operator-api 1장) */
export function stageOf(error: unknown): LoginStage | null {
  if (errorKind(error) !== 'alreadyProcessed') {
    return null;
  }
  const status = ((error as ApiClientError).details as { currentStatus?: string } | null)?.currentStatus;
  return status && STAGES.includes(status) ? (status as LoginStage) : null;
}

/** 로그인 단계 API를 부르고 다음 단계를 돌려준다. 다른 탭에서 이미 지난 단계면 지금 단계를 돌려준다 */
export async function sendStep(path: string, json: unknown): Promise<LoginStage> {
  try {
    return (await apiFetch<{ stage: LoginStage }>(`${AUTH_API}${path}`, { method: 'POST', json })).stage;
  } catch (error) {
    const stage = stageOf(error);
    if (stage) {
      return stage;
    }
    throw error;
  }
}

type ActivityHandlers = {
  /** 사용 중임을 서버에 알림 */
  notify: () => void;
  /** 로그인이 끝났는지 서버에 물음 */
  checkLogin: () => void;
};

/**
 * 키보드와 마우스 입력을 지켜보며 사용 중임을 알리고, 오래 쓰지 않으면 로그인이 끝났는지 묻는다 (002 research R3)
 *
 * 웹이 스스로 로그아웃시키지는 않는다. 가만히 둔 탭이 다른 탭의 작업을 끊지 않게 하기 위해서다.
 *
 * @returns 지켜보기를 멈추는 함수
 */
export function watchActivity({ notify, checkLogin }: ActivityHandlers): () => void {
  // 화면을 열 때 내 계정을 읽는 것이 첫 알림
  let notifiedAt = Date.now();
  let trailing: ReturnType<typeof setTimeout> | undefined;
  let idle: ReturnType<typeof setTimeout>;

  const waitIdle = (delay: number) => {
    idle = setTimeout(() => {
      checkLogin();
      waitIdle(RECHECK_MS);
    }, delay);
  };

  const send = () => {
    clearTimeout(trailing);
    trailing = undefined;
    notifiedAt = Date.now();
    notify();
  };

  const onInput = () => {
    clearTimeout(idle);
    waitIdle(IDLE_MS);
    const wait = notifiedAt + NOTIFY_EVERY_MS - Date.now();
    if (wait <= 0) {
      send();
    } else {
      trailing ??= setTimeout(send, wait);
    }
  };

  waitIdle(IDLE_MS);
  INPUT_EVENTS.forEach((type) => window.addEventListener(type, onInput, { capture: true, passive: true }));
  return () => {
    clearTimeout(idle);
    clearTimeout(trailing);
    INPUT_EVENTS.forEach((type) => window.removeEventListener(type, onInput, { capture: true }));
  };
}
