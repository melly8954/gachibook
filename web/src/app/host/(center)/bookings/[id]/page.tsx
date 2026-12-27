import { notFound } from 'next/navigation';

import { isId } from '@/lib/route/isId';

import { HostBookingDetail } from './HostBookingDetail';

/** H-08 예약 상세 (008 FR-004, FR-010, FR-014) */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  if (!isId(id)) {
    notFound();
  }
  return <HostBookingDetail key={id} id={id} />;
}
