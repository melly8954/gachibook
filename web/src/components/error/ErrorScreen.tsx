'use client';

import { errorKind } from '@gachibook/shared';

import { Forbidden } from './Forbidden';
import { NotFound } from './NotFound';
import { TemporaryError } from './TemporaryError';

/** 화면 데이터를 불러오지 못했을 때 API 오류에 맞는 오류 화면 */
export function ErrorScreen({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  switch (errorKind(error)) {
    // 로그인 화면으로 옮기는 동안 비워 둠
    case 'login':
      return null;
    case 'forbidden':
      return <Forbidden />;
    case 'notFound':
      return <NotFound />;
    default:
      return <TemporaryError onRetry={onRetry} />;
  }
}
