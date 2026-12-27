import type { components } from '@gachibook/api-types';
import { errorKind } from '@gachibook/shared';
import { useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';

import { apiFetch } from '@/lib/api/client';
import { releasePush } from '@/lib/notification/push';

import { clearTokens, readTokens, saveTokens } from './tokenStore';

export type MyInfo = components['schemas']['MyInfo'];
type LoginResponse = components['schemas']['LoginResponse'];

export const MEMBER_QUERY_KEY = ['member'];

/** 로그인한 회원. 로그인 전이면 null이고, 네트워크 오류처럼 알 수 없는 실패는 그대로 던진다 */
export async function readMember(): Promise<MyInfo | null> {
  if ((await readTokens()) === null) {
    return null;
  }
  try {
    return await apiFetch<MyInfo>('/api/me');
  } catch (error) {
    // 갱신까지 401이면 로그인 전으로 읽어, 누구나 여는 화면이 로그인 화면으로 옮겨 가지 않게 함
    if (errorKind(error) === 'login') {
      return null;
    }
    throw error;
  }
}

/** 로그인 전에도 여는 화면이 보는 로그인 상태 (004 screens 3장) */
export const useMember = () => useQuery({ queryKey: MEMBER_QUERY_KEY, queryFn: readMember });

/** 고친 내 정보를 화면에 바로 보이는 함수 */
export function useSetMember() {
  const queryClient = useQueryClient();
  return (member: MyInfo) => queryClient.setQueryData(MEMBER_QUERY_KEY, member);
}

const loginListeners = new Set<() => void>();

/** 이 기기에서 새로 로그인할 때마다 부른다. 접근 토큰 갱신은 로그인이 아니다 */
export function subscribeLogin(listener: () => void) {
  loginListeners.add(listener);
  return () => void loginListeners.delete(listener);
}

/** 로그인, 가입, 탈퇴 철회의 응답으로 받은 토큰을 보관한다 */
export async function saveLogin({ tokens }: LoginResponse): Promise<void> {
  if (tokens === null) {
    throw new Error('앱의 로그인 응답에 토큰이 없음');
  }
  await saveTokens(tokens);
  loginListeners.forEach((listener) => listener());
}

/**
 * 로그인 화면 아래에 남아 있던 화면의 데이터를 새 로그인으로 다시 받는다 (001 FR-009)
 *
 * 데이터를 비우면 그 화면의 양식도 사라진다. 그래서 만료되기 전과 같은 회원이면 비우지 않아 입력을 남기고,
 * 다른 회원이거나 알 수 없으면 앞사람의 데이터와 입력이 보이지 않게 모두 비운다.
 */
export function refreshAfterLogin(queryClient: QueryClient, email?: string): void {
  const previous = queryClient.getQueryData<MyInfo | null>(MEMBER_QUERY_KEY);
  // 이메일은 회원마다 하나이고 바꿀 수 없음(004 FR-001). 서버는 소문자로 바꿔 보관함
  if (!previous || previous.email !== email?.trim().toLowerCase()) {
    void queryClient.resetQueries();
    return;
  }
  // 받지 못한 데이터는 비워, 다시 받는 동안 로그인 안내가 남지 않게 함
  void queryClient.resetQueries({ predicate: ({ state }) => state.data === undefined || state.status === 'error' });
  void queryClient.invalidateQueries({ predicate: ({ state }) => state.data !== undefined });
}

/** 이 기기의 로그인을 끝내고 그 사람의 데이터를 모두 비운다 (004 screens 3장) */
export async function endLogin(queryClient: QueryClient): Promise<void> {
  await clearTokens();
  // 이미 보낸 요청의 답이 비운 자리에 다시 들어오지 않게 함
  await queryClient.cancelQueries();
  const cache = queryClient.getQueryCache();
  for (const query of cache.getAll()) {
    if (query.queryKey[0] === MEMBER_QUERY_KEY[0]) {
      continue;
    }
    if (query.getObserversCount() > 0) {
      // 앱은 떠난 화면도 남아 있음. 여기서 다시 받으면 401로 로그인 화면이 열리므로, 그 화면을 열 때 받게 비우기만 함
      query.reset();
    } else {
      cache.remove(query);
    }
  }
  queryClient.setQueryData(MEMBER_QUERY_KEY, null);
}

/** 로그아웃. 서버에 닿지 않아도 이 기기의 로그인은 끝난다 */
export async function logout(queryClient: QueryClient): Promise<void> {
  const tokens = await readTokens();
  await endLogin(queryClient);
  void releasePush();
  if (tokens !== null) {
    const json = { refreshToken: tokens.refreshToken };
    void apiFetch('/api/auth/logout', { method: 'POST', json }).catch(() => undefined);
  }
}
