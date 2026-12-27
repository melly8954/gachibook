import { notFound } from 'next/navigation';

import { BannerEdit } from '@/components/home/BannerEditor';
import { isId } from '@/lib/route/isId';

/** A-16 배너 상세·수정 (010 FR-001) */
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  if (!isId(id)) {
    notFound();
  }
  return <BannerEdit key={id} id={id} />;
}
