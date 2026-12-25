'use client';

import { ScreenHeader } from '@/components/layout/ScreenHeader';
import { MemberOnly } from '@/components/member/MemberOnly';

// TODO: 내 예약 화면 내용 (specs/008-booking)
export default function Page() {
  return (
    <>
      <ScreenHeader title="내 예약" />
      <MemberOnly>{() => null}</MemberOnly>
    </>
  );
}
