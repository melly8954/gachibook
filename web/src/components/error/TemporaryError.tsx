'use client';

import { CircleAlert } from 'lucide-react';

import { useArea } from '@/lib/area/AreaProvider';

import { ErrorPanel } from './ErrorPanel';

/** E-03 일시 오류 */
export function TemporaryError({ onRetry }: { onRetry: () => void }) {
  const { copy } = useArea();
  return <ErrorPanel icon={CircleAlert} title={copy.temporaryTitle} body={copy.temporaryBody} onRetry={onRetry} />;
}
