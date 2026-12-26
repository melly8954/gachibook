import type { components } from '@gachibook/api-types';
import { formatPrice, parseResponse } from '@gachibook/shared';
import type { Metadata } from 'next';

import { API_ORIGIN } from '@/lib/serverEnv';

const LIMIT_MS = 3000;

/** 프로그램 링크의 미리보기. 볼 수 없거나 3초 안에 답이 없으면 비워 서비스 기본 미리보기를 쓰게 한다 (007 FR-003) */
export async function fetchPreview(programId: string): Promise<Metadata> {
  try {
    const response = await fetch(`${API_ORIGIN}/api/programs/${programId}`, {
      signal: AbortSignal.timeout(LIMIT_MS),
      cache: 'no-store',
    });
    const program = await parseResponse<components['schemas']['ProgramView']>(response);
    const { title } = program;
    const description = `${formatPrice(program.price)} · ${program.place.regionName}`;
    return {
      title,
      description,
      openGraph: {
        siteName: '가치북',
        title,
        description,
        type: 'website',
        locale: 'ko_KR',
        url: `/programs/${programId}`,
        images: [program.previewImageUrl],
      },
    };
  } catch {
    return {};
  }
}
