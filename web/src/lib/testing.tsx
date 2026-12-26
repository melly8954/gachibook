import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import { vi } from 'vitest';

import { ToastProvider } from '@/components/feedback/Toast';
import type { Area } from '@/lib/area/area';
import { AreaProvider } from '@/lib/area/AreaProvider';

type Sent = { method: string; path: string; body: unknown };
type Reply = { status?: number; data?: unknown; error?: Record<string, unknown> };

/** 서버의 응답을 차례로 흉내 내고, 받은 요청을 돌려준다 */
export function stubServer(...replies: Reply[]): Sent[] {
  const sent: Sent[] = [];
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    sent.push({ method: init.method ?? 'GET', path, body: init.body ? JSON.parse(String(init.body)) : undefined });
    const { status = 200, data = null, error } = replies[sent.length - 1];
    const failure = error && { message: '서버가 준 안내예요.', fieldErrors: null, details: null, traceId: '', ...error };
    return new Response(JSON.stringify({ success: !error, data, error: failure ?? null }), { status });
  });
  return sent;
}

/** 그 영역의 화면처럼 그린다 */
export const renderInArea = (area: Area, children: React.ReactNode) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AreaProvider area={area}>
        <ToastProvider>{children}</ToastProvider>
      </AreaProvider>
    </QueryClientProvider>,
  );
export const renderInHostCenter = (children: React.ReactNode) => renderInArea('host', children);

/** jsdom에 없는 확인 창 기능 */
export function stubDialog() {
  HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
    this.open = true;
  };
  HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
    this.open = false;
  };
}
