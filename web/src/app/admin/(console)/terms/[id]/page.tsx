import { notFound } from 'next/navigation';

import { isTermsId } from '@/components/terms/adminTerms';
import { TermsDetail } from '@/components/terms/TermsDetail';

/** A-21 약관 버전 상세 (003 FR-002) */
export default async function Page({ params }: PageProps<'/admin/terms/[id]'>) {
  const { id } = await params;
  if (!isTermsId(id)) {
    notFound();
  }
  return <TermsDetail id={id} />;
}
