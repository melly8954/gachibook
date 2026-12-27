import { notFound } from 'next/navigation';

import { isId } from '@/lib/route/isId';

import { BookingScreen } from './BookingScreen';

type Props = {
  params: Promise<{ programId: string }>;
  searchParams: Promise<{ scheduleId?: string | string[] }>;
};

/** C-04 예약 신청 (008 FR-001, FR-004, FR-013) */
export default async function Page({ params, searchParams }: Props) {
  const { programId } = await params;
  const { scheduleId } = await searchParams;
  if (!isId(programId) || typeof scheduleId !== 'string' || !isId(scheduleId)) {
    notFound();
  }
  return <BookingScreen programId={programId} />;
}
