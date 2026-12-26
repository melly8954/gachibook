import { afterEach, expect, it, vi } from 'vitest';

import { fetchPreview } from './fetchPreview';

const PROGRAM = {
  title: '주말 도자기 원데이 클래스',
  price: 45000,
  place: { regionName: '마포구' },
  previewImageUrl: 'https://files.example/a-800.jpg',
};

const answer = (status: number, body: object) =>
  vi.fn<typeof fetch>(async () => new Response(JSON.stringify(body), { status }));

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

it('제목, 가격과 지역, 작은 대표 사진을 담는다', async () => {
  vi.stubGlobal('fetch', answer(200, { success: true, data: PROGRAM, error: null }));
  const preview = await fetchPreview('12');
  expect(preview).toMatchObject({ title: PROGRAM.title, description: '45,000원 · 마포구' });
  expect(preview.openGraph).toMatchObject({
    title: PROGRAM.title,
    description: '45,000원 · 마포구',
    url: '/programs/12',
    images: [PROGRAM.previewImageUrl],
  });
});

it('0원은 무료다', async () => {
  vi.stubGlobal('fetch', answer(200, { success: true, data: { ...PROGRAM, price: 0 }, error: null }));
  expect((await fetchPreview('12')).description).toBe('무료 · 마포구');
});

it.each([404, 500])('서버가 %i로 답하면 기본 미리보기를 쓴다', async (status) => {
  const error = { code: 'PROGRAM_UNAVAILABLE', message: '', fieldErrors: null, details: null, traceId: '' };
  vi.stubGlobal('fetch', answer(status, { success: false, data: null, error }));
  expect(await fetchPreview('12')).toEqual({});
});

it('3초까지만 기다리고, 넘기면 기본 미리보기를 쓴다', async () => {
  const limit = new AbortController();
  const timeout = vi.spyOn(AbortSignal, 'timeout').mockReturnValue(limit.signal);
  // 답하지 않다가 기다리는 시간이 끝나야 실패하는 서버
  vi.stubGlobal('fetch', (_url: string, { signal }: RequestInit) =>
    new Promise((_resolve, reject) => signal?.addEventListener('abort', () => reject(signal.reason))),
  );
  const preview = fetchPreview('12');
  expect(timeout).toHaveBeenCalledWith(3000);
  limit.abort();
  expect(await preview).toEqual({});
});
