'use client';

import { createContext, useContext } from 'react';

import { AREAS, type Area } from './area';
import { copyOf } from './copy';

const AreaContext = createContext<Area>('customer');

export function AreaProvider({ area, children }: { area: Area; children: React.ReactNode }) {
  return <AreaContext value={area}>{children}</AreaContext>;
}

/** 공통 부품이 영역에 맞는 크기, 말투, 경로를 고르는 값 */
export function useArea() {
  const area = useContext(AreaContext);
  return { area, isManage: area !== 'customer', copy: copyOf(area), ...AREAS[area] };
}
