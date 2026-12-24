'use client';

import { useEffect } from 'react';

import { TemporaryError } from './TemporaryError';

/** 영역별 error.tsx의 내용 */
export function RenderError({ error, retry }: { error: unknown; retry: () => void }) {
  useEffect(() => console.error(error), [error]);
  return <TemporaryError onRetry={retry} />;
}
