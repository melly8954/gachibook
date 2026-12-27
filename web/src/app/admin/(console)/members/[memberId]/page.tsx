import { notFound } from 'next/navigation';

import { isId } from '@/lib/route/isId';

import { MemberDetail } from './MemberDetail';

/** A-09 회원 상세 (011 FR-003, FR-004) */
export default async function Page({ params }: { params: Promise<{ memberId: string }> }) {
  const { memberId } = await params;
  if (!isId(memberId)) {
    notFound();
  }
  return <MemberDetail key={memberId} id={memberId} />;
}
