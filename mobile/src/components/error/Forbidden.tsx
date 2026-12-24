import { POLITE_COPY } from '@gachibook/shared';
import Lock from 'lucide-react-native/icons/lock';

import { ErrorPanel } from './ErrorPanel';

/** E-02 권한 없음 */
export const Forbidden = () => (
  <ErrorPanel icon={Lock} title={POLITE_COPY.forbiddenTitle} body={POLITE_COPY.forbiddenBody} />
);
