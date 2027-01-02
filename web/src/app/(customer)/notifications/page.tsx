'use client';

import { Suspense } from 'react';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { MemberOnly } from '@/components/member/MemberOnly';
import { NotificationInbox } from '@/components/notification/NotificationInbox';
import { ButtonLink } from '@/components/ui/Button';

/** C-16 알림함 (009 FR-004) */
export default function Page() {
  return (
    <div className="mx-auto max-w-[760px]">
      <ScreenHeader title="알림함" />
      <MemberOnly>
        {() => (
          <Suspense>
            <NotificationInbox emptyAction={<ButtonLink href="/programs">프로그램 둘러보기</ButtonLink>} />
          </Suspense>
        )}
      </MemberOnly>
    </div>
  );
}
