import { ScreenHeader } from '@/components/layout/ScreenHeader';

import { Home } from './Home';

/** C-01 홈 (010 FR-004) */
export default function Page() {
  return (
    <>
      <ScreenHeader title="홈" wideTitle={null} />
      <Home />
    </>
  );
}
