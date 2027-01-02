import { Suspense } from 'react';

import { PageHeader } from '@/components/layout/PageHeader';
import { NotificationInbox } from '@/components/notification/NotificationInbox';

/** H-11 알림함 (009 FR-004) */
export default function Page() {
  return (
    <>
      <PageHeader title="알림함" crumb="호스트 센터" />
      <Suspense>
        <NotificationInbox />
      </Suspense>
    </>
  );
}
