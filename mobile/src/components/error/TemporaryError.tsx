import { POLITE_COPY } from '@gachibook/shared';
import CircleAlert from 'lucide-react-native/icons/circle-alert';

import { ErrorPanel } from './ErrorPanel';

/** E-03 일시 오류. 서버 오류와 네트워크 끊김에 함께 쓴다 */
export const TemporaryError = ({ onRetry }: { onRetry: () => void }) => (
  <ErrorPanel
    icon={CircleAlert}
    title={POLITE_COPY.temporaryTitle}
    body={POLITE_COPY.temporaryBody}
    onRetry={onRetry}
  />
);
