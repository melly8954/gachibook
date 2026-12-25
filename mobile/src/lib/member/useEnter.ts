import { useQueryClient } from '@tanstack/react-query';
import { useLocalSearchParams, useRouter } from 'expo-router';

import { safeNextPath } from '@/lib/auth/nextPath';

/** 로그인이나 가입을 마친 뒤 할 일. 앞사람의 데이터를 비우고 원래 화면으로 돌아간다 (001 FR-009) */
export function useEnter() {
  const goNext = useGoNext();
  const queryClient = useQueryClient();
  return () => {
    goNext();
    // 로그인 화면 아래에 남아 있던 화면은 새 로그인으로 다시 받음
    void queryClient.resetQueries();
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
