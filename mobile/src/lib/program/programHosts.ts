import type { components } from '@gachibook/api-types';
import { useQuery } from '@tanstack/react-query';

import { apiFetch } from '@/lib/api/client';

/** 조건으로 걸린 호스트. 받기 전이거나 조건이 없으면 undefined, 목록에 나올 프로그램이 없으면 빈 목록이다 */
export function useHostById(hostId: number) {
  const api = `/api/program-hosts?id=${hostId}`;
  return useQuery({
    queryKey: [api],
    queryFn: () => apiFetch<components['schemas']['ProgramHostList']>(api),
    enabled: hostId > 0,
  }).data?.items;
}
