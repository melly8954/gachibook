import { useQueryClient } from '@tanstack/react-query';
import { useRouter, useSearchParams } from 'next/navigation';

import { safeNextPath } from '@/lib/auth/nextPath';

import { readMember, type MyInfo } from './session';

/**
 * 로그인한 회원을 보낼 주소를 정하는 함수
 *
 * 회원 정보로 갈라지는 화면만 `read`를 불러, 필요 없는 화면이 서버에 한 번 더 묻지 않게 한다.
 */
export type Destination = (next: string | null, read: () => Promise<MyInfo | null>) => string | Promise<string>;

/** 손님 웹의 원래 화면이나 홈 (001 FR-009) */
export const toCustomer: Destination = (next) => safeNextPath(next, 'customer');

/** 호스트면 호스트 센터, 아니면 입점 신청·상태 화면 (005 H-01) */
export const toHostCenter: Destination = async (next, read) =>
  (await read())?.host ? safeNextPath(next, 'host') : '/me/host-application';

/** 로그인이나 가입을 마친 뒤 할 일. 앞사람의 데이터를 비우고 원래 화면으로 보낸다 (001 FR-009) */
export function useEnter(destination: Destination = toCustomer) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const next = useSearchParams().get('next');
  return async () => {
    queryClient.removeQueries();
    router.replace(await destination(next, readMember));
  };
}

/** 로그인과 가입 화면 사이를 오갈 때 `next`를 들고 가는 주소 */
export function useWithNext() {
  const next = useSearchParams().get('next');
  return (path: string) => (next ? `${path}?next=${encodeURIComponent(next)}` : path);
}
