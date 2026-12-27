'use client';

import { MemberOnly } from '@/components/member/MemberOnly';

import { BookingDetail } from './BookingDetail';

export const BookingDetailScreen = ({ id }: { id: string }) => (
  <MemberOnly>{() => <BookingDetail key={id} id={id} />}</MemberOnly>
);
