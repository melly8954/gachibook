import type { Metadata } from 'next';
import { notFound } from 'next/navigation';

import { fetchPreview } from '@/lib/program/fetchPreview';

import { ProgramDetail } from './ProgramDetail';

type Props = { params: Promise<{ programId: string }> };

// 서버가 읽을 수 있는 번호만 받음
const isProgramId = (value: string) => /^[1-9]\d{0,17}$/.test(value);

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { programId } = await params;
  return isProgramId(programId) ? fetchPreview(programId) : {};
}

/** C-03 프로그램 상세 (007 FR-001~FR-003) */
export default async function Page({ params }: Props) {
  const { programId } = await params;
  if (!isProgramId(programId)) {
    notFound();
  }
  return <ProgramDetail key={programId} programId={programId} />;
}
