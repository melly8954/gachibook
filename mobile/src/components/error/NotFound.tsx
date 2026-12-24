import { POLITE_COPY } from '@gachibook/shared';
import Search from 'lucide-react-native/icons/search';

import { ErrorPanel } from './ErrorPanel';

/** E-01 찾을 수 없음 */
export const NotFound = () => (
  <ErrorPanel icon={Search} title={POLITE_COPY.notFoundTitle} body={POLITE_COPY.notFoundBody} />
);
