'use client';

import { Search } from 'lucide-react';

import { useArea } from '@/lib/area/AreaProvider';

import { ErrorPanel } from './ErrorPanel';

/** E-01 찾을 수 없음 */
export function NotFound() {
  const { copy } = useArea();
  return <ErrorPanel icon={Search} title={copy.notFoundTitle} body={copy.notFoundBody} />;
}
