import type { components } from '@gachibook/api-types';
import { errorKind } from '@gachibook/shared';
import { useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';

import { LOGIN_QUERY_KEY } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';
import { forgetBrowserPush } from '@/lib/notification/browserPush';

export type MyInfo = components['schemas']['MyInfo'];

/** 로그인한 회원. 로그인 전이면 null이고, 네트워크 오류처럼 알 수 없는 실패는 그대로 던진다 */
export async function readMember(): Promise<MyInfo | null> {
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
export const useMember = () => useQuery({ queryKey: LOGIN_QUERY_KEY, queryFn: readMember });

/** 앞서 로그인했던 사람의 데이터를 모두 비운다 (004 screens 3장) */
export async function forgetMember(queryClient: QueryClient): Promise<void> {
  // 로그인이 끝나 서버도 더 보내지 않으므로 구독이 없어지기를 기다리지 않음 (009 research R5)
  void forgetBrowserPush();
  // 이미 보낸 요청의 답이 비운 자리에 다시 들어오지 않게 함
  await queryClient.cancelQueries();
  queryClient.removeQueries({ predicate: ({ queryKey }) => queryKey[0] !== LOGIN_QUERY_KEY[0] });
  queryClient.setQueryData(LOGIN_QUERY_KEY, null);
}

/** 고친 내 정보를 화면에 바로 보이는 함수 */
export function useSetMember() {
  const queryClient = useQueryClient();
  return (member: MyInfo) => queryClient.setQueryData(LOGIN_QUERY_KEY, member);
}
