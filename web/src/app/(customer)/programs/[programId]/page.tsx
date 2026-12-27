import type { Metadata } from 'next';
import { notFound } from 'next/navigation';

import { fetchPreview } from '@/lib/program/fetchPreview';
import { isId } from '@/lib/route/isId';

import { ProgramDetail } from './ProgramDetail';

type Props = { params: Promise<{ programId: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { programId } = await params;
  return isId(programId) ? fetchPreview(programId) : {};
}

/** C-03 프로그램 상세 (007 FR-001~FR-003) */
export default async function Page({ params }: Props) {
  const { programId } = await params;
  if (!isId(programId)) {
    notFound();
  }
  return <ProgramDetail key={programId} programId={programId} />;
}
