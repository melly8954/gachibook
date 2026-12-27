import { notFound } from 'next/navigation';

import { isId } from '@/lib/route/isId';

import { AdminBookingDetail } from './AdminBookingDetail';

/** A-13 예약 상세 (011 FR-001, FR-004, 008 FR-007) */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  if (!isId(id)) {
    notFound();
  }
  return <AdminBookingDetail key={id} id={id} />;
}
