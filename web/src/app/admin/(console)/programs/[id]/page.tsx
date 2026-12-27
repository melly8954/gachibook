import { notFound } from 'next/navigation';

import { isId } from '@/lib/route/isId';

import { AdminProgramDetail } from './AdminProgramDetail';

/** A-11 프로그램 상세 (011 FR-001, 006 FR-010) */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  if (!isId(id)) {
    notFound();
  }
  return <AdminProgramDetail key={id} id={id} />;
}
