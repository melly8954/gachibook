import { notFound } from 'next/navigation';

import { isTermsId } from '@/components/terms/adminTerms';
import { TermsEdit } from '@/components/terms/TermsEdit';

/** A-22 양식으로 시행 예정 버전 수정 (003 FR-002) */
export default async function Page({ params }: PageProps<'/admin/terms/[id]/edit'>) {
  const { id } = await params;
  if (!isTermsId(id)) {
    notFound();
  }
  return <TermsEdit id={id} />;
}
