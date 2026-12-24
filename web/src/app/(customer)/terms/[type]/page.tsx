import { TERMS_KINDS } from '@gachibook/shared';
import { notFound } from 'next/navigation';

import { TermsView } from '@/components/terms/TermsView';

/** C-15 약관 보기 (003 FR-002) */
export default async function Page({ params, searchParams }: PageProps<'/terms/[type]'>) {
  const { type: slug } = await params;
  const kind = TERMS_KINDS.find((item) => item.slug === slug);
  if (!kind) {
    notFound();
  }
  return <TermsView type={kind.type} wantsUpcoming={(await searchParams).version === 'upcoming'} />;
}
