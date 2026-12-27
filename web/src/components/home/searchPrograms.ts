import type { components } from '@gachibook/api-types';

import { apiFetch } from '@/lib/api/client';

import type { Target } from './TargetSearch';

/** 배너와 추천에 고를 프로그램을 제목이나 활동명으로 찾기 */
export async function searchPrograms(keyword: string): Promise<Target[]> {
  const { items } = await apiFetch<components['schemas']['ProgramOptionList']>(
    `/api/admin/program-options?${new URLSearchParams({ keyword })}`,
  );
  return items.map(({ id, title, hostActivityName, visible }) => ({ id, name: title, detail: hostActivityName, visible }));
}
