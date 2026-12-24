'use client';

import { CircleAlert, CircleCheck, X } from 'lucide-react';
import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react';

const SUCCESS_MS = 3000;
const MAX_VISIBLE = 3;

type ToastItem = { id: number; kind: 'success' | 'error'; message: string };
type ShowToast = Record<ToastItem['kind'], (message: string) => void>;

const ToastContext = createContext<ShowToast>({ success: () => undefined, error: () => undefined });

/** 처리 결과의 짧은 안내. 성공은 잠깐, 실패는 닫을 때까지 보인다 (001 FR-010, ui-design 7장) */
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }: { children: React.ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const nextId = useRef(0);

  const close = useCallback((id: number) => setToasts((items) => items.filter((item) => item.id !== id)), []);
  const show = useMemo<ShowToast>(() => {
    const add = (kind: ToastItem['kind'], message: string) => {
      const id = nextId.current++;
      setToasts((items) => [...items, { id, kind, message }]);
      return id;
    };
    return {
      success: (message) => {
        const id = add('success', message);
        setTimeout(() => close(id), SUCCESS_MS);
      },
      error: (message) => void add('error', message),
    };
  }, [close]);

  return (
    <ToastContext value={show}>
      {children}
      <div className="pointer-events-none fixed inset-x-4 bottom-20 z-50 flex flex-col gap-2 md:inset-x-auto md:top-20 md:right-6 md:bottom-auto md:w-90">
        {/* 넷 이상이면 최근 것부터 보이고, 닫으면 앞의 것이 나타남 */}
        {toasts.slice(-MAX_VISIBLE).map(({ id, kind, message }) => (
          <div
            key={id}
            role={kind === 'error' ? 'alert' : 'status'}
            className="pointer-events-auto flex items-center gap-3 rounded-control border border-divider bg-card px-4 py-3 shadow-floating"
          >
            {kind === 'error' ? (
              <CircleAlert aria-hidden className="size-5 shrink-0 text-error" />
            ) : (
              <CircleCheck aria-hidden className="size-5 shrink-0 text-success" />
            )}
            <p className="min-w-0 flex-1 break-words">{message}</p>
            {kind === 'error' && (
              <button type="button" aria-label="닫기" onClick={() => close(id)} className="-m-2 p-2 text-text-muted">
                <X aria-hidden className="size-5" />
              </button>
            )}
          </div>
        ))}
      </div>
    </ToastContext>
  );
}
