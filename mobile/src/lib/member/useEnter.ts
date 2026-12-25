import { useQueryClient } from '@tanstack/react-query';
import { useLocalSearchParams, useRouter } from 'expo-router';

import { safeNextPath } from '@/lib/auth/nextPath';

import { refreshAfterLogin } from './session';

/**
 * 로그인이나 가입을 마친 뒤 할 일. 원래 화면으로 돌아가고, 앞사람의 데이터가 있으면 비운다 (001 FR-009)
 *
 * 로그인했으면 그 이메일을 넘긴다. 넘기지 않으면 새 회원으로 본다.
 */
export function useEnter() {
  const goNext = useGoNext();
  const queryClient = useQueryClient();
  return (email?: string) => {
    goNext();
    refreshAfterLogin(queryClient, email);
  };
}

/** 로그인 화면을 연 화면으로 돌아가는 함수. 그 화면이 남아 있으면 위에 쌓인 화면만 닫는다 */
export function useGoNext() {
  const router = useRouter();
  const { next } = useLocalSearchParams<{ next?: string }>();
  return () => router.dismissTo(safeNextPath(next) as '/');
}

/** 로그인과 가입 화면 사이를 오갈 때 `next`를 들고 가는 경로 */
export function useWithNext() {
  const { next } = useLocalSearchParams<{ next?: string }>();
  return <P extends '/login' | '/signup' | '/password-reset'>(path: P) =>
    (next ? `${path}?next=${encodeURIComponent(next)}` : path) as P;
}
