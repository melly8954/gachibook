import { toTermsType } from '@/components/terms/adminTerms';
import { TermsCreate } from '@/components/terms/TermsCreate';

/** A-22 약관 새 버전 등록 (003 FR-002) */
export default async function Page({ searchParams }: PageProps<'/admin/terms/new'>) {
  return <TermsCreate initialType={toTermsType((await searchParams).type)} />;
}
