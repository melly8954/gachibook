import { errorKind } from '@gachibook/shared';

import { Forbidden } from './Forbidden';
import { LoginRequired } from './LoginRequired';
import { NotFound } from './NotFound';
import { TemporaryError } from './TemporaryError';

/** 화면 데이터를 불러오지 못했을 때 API 오류에 맞는 오류 화면 */
export function ErrorScreen({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  switch (errorKind(error)) {
    case 'login':
      return <LoginRequired />;
    case 'forbidden':
      return <Forbidden />;
    case 'notFound':
      return <NotFound />;
    default:
      return <TemporaryError onRetry={onRetry} />;
  }
}
