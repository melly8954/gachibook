import { useQueryClient } from '@tanstack/react-query';
import { useRouter, useSearchParams } from 'next/navigation';

import { safeNextPath } from '@/lib/auth/nextPath';

/** 로그인이나 가입을 마친 뒤 할 일. 앞사람의 데이터를 비우고 원래 화면으로 보낸다 (001 FR-009) */
export function useEnter() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const next = useSearchParams().get('next');
  return () => {
    queryClient.removeQueries();
    router.replace(safeNextPath(next, 'customer'));
  };
}

/** 로그인과 가입 화면 사이를 오갈 때 `next`를 들고 가는 주소 */
export function useWithNext() {
  const next = useSearchParams().get('next');
  return (path: string) => (next ? `${path}?next=${encodeURIComponent(next)}` : path);
}
