import type { components } from '@gachibook/api-types';
import { errorKind } from '@gachibook/shared';

import { LOGIN_QUERY_KEY } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';

export type MyHost = components['schemas']['MyHost'];

// 호스트 API가 403을 주면 로그인 정보와 함께 다시 읽히게 같은 키 아래에 둠
export const HOST_QUERY_KEY = [...LOGIN_QUERY_KEY, 'host'];

/** 로그인한 호스트. 호스트가 아닌 회원과 그만둔 호스트면 null이다 (005 host-api 2장) */
export async function readHost(): Promise<MyHost | null> {
  try {
    return await apiFetch<MyHost>('/api/host/me');
  } catch (error) {
    // 던지면 ApiProvider가 로그인 정보를 다시 읽어 403이 되풀이됨
    if (errorKind(error) === 'forbidden') {
      return null;
    }
    throw error;
  }
}
