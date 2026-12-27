import { notFound } from 'next/navigation';

import { isId } from '@/lib/route/isId';

import { NoticeDetail } from './NoticeDetail';

/** C-13 공지 상세 (010 FR-003) */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  if (!isId(id)) {
    notFound();
  }
  return <NoticeDetail key={id} id={id} />;
}
