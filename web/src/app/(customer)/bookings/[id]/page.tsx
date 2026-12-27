import { notFound } from 'next/navigation';

import { isId } from '@/lib/route/isId';

import { BookingDetailScreen } from './BookingDetailScreen';

/** C-06 내 예약 상세 (008 FR-006, FR-011, FR-015) */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  if (!isId(id)) {
    notFound();
  }
  return <BookingDetailScreen id={id} />;
}
