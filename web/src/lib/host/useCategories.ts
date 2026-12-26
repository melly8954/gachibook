import type { components } from '@gachibook/api-types';
import { useQuery } from '@tanstack/react-query';

import { apiFetch } from '@/lib/api/client';

const API = '/api/categories';

/** 프로그램에 고를 수 있는 카테고리. 숨긴 것은 들어 있지 않다 (003 FR-001) */
export const useCategories = () =>
  useQuery({
    queryKey: [API],
    queryFn: async () => (await apiFetch<components['schemas']['PublicCategoryList']>(API)).items,
  });
