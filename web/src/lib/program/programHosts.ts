import type { components } from '@gachibook/api-types';
import { useQuery } from '@tanstack/react-query';

import { apiFetch } from '@/lib/api/client';

const HOSTS_API = '/api/program-hosts';

export type ProgramHost = components['schemas']['HostName'];

function useHosts(name: 'id' | 'keyword', value: string) {
  const query = new URLSearchParams({ [name]: value }).toString();
  return useQuery({
    queryKey: [HOSTS_API, query],
    queryFn: () => apiFetch<components['schemas']['ProgramHostList']>(`${HOSTS_API}?${query}`),
    enabled: value !== '',
  }).data?.items;
}

/** 활동명이 검색어와 맞는 호스트. 받기 전이거나 검색어가 없으면 undefined다 */
export const useHostsByName = (keyword: string): ProgramHost[] | undefined => useHosts('keyword', keyword);

/** 조건으로 걸린 호스트. 목록에 나올 프로그램이 없으면 빈 목록이다 */
export const useHostById = (hostId: number): ProgramHost[] | undefined => useHosts('id', hostId ? String(hostId) : '');
