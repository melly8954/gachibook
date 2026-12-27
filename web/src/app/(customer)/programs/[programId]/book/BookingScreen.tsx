'use client';

import { MemberOnly } from '@/components/member/MemberOnly';

import { BookingForm } from './BookingForm';

/** 로그인하지 않았으면 일정과 인원을 지닌 채 로그인하러 보낸다 (008 contracts/screens.md 2장) */
export const BookingScreen = ({ programId }: { programId: string }) => (
  <MemberOnly>{(member) => <BookingForm programId={programId} member={member} />}</MemberOnly>
);
