import { notFound } from 'next/navigation';

import { NoticeEdit } from '@/components/notice/NoticeEditor';
import { isId } from '@/lib/route/isId';

/** A-19 공지 상세·수정 (010 FR-003) */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  if (!isId(id)) {
    notFound();
  }
  return <NoticeEdit key={id} id={id} />;
}
