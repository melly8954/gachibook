'use client';

import { Lock } from 'lucide-react';

import { useArea } from '@/lib/area/AreaProvider';

import { ErrorPanel } from './ErrorPanel';

/** E-02 권한 없음 */
export function Forbidden() {
  const { copy } = useArea();
  return <ErrorPanel icon={Lock} title={copy.forbiddenTitle} body={copy.forbiddenBody} />;
}
