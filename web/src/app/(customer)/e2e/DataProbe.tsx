'use client';

import { useQuery } from '@tanstack/react-query';

import { QueryView } from '@/components/list/QueryView';
import { apiFetch } from '@/lib/api/client';

/** e2e 전용. API 응답에 따라 내용이나 오류 화면을 보인다 */
export function DataProbe({ api }: { api: string }) {
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<string>(api) });
  return <QueryView query={query}>{(text) => <Content text={text} />}</QueryView>;
}

function Content({ text }: { text: string }) {
  if (text === 'render-error') {
    throw new Error('화면을 그리다 난 오류');
  }
  return <p>{text}</p>;
}
