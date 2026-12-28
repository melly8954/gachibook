'use client';

import { Bell, CircleAlert, CircleCheck, X } from 'lucide-react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react';

const SHORT_MS = 3000;
const MAX_VISIBLE = 3;
const CONTENT = 'flex items-center gap-3 px-4 py-3';

/** 도착한 알림의 안내를 눌렀을 때 갈 곳 */
type ToastLink = {
  href: string;
  /** 새 탭으로 열거나 이탈 경고를 거쳐 갈 때도 할 일을 알 수 있게 `href`에 덧붙이는 값 */
  hash: string;
  onOpen: () => void;
};
type ToastItem = { id: number; message: string } & ({ kind: 'success' | 'error' } | { kind: 'arrived'; link: ToastLink });
type ShowToast = Record<'success' | 'error', (message: string) => void> & {
  /** 사용 중 도착한 알림 (009 FR-006) */
  arrived: (message: string, link: ToastLink) => void;
};

const ToastContext = createContext<ShowToast>({
  success: () => undefined,
  error: () => undefined,
  arrived: () => undefined,
});

/** 처리 결과와 도착한 알림의 짧은 안내. 실패만 닫을 때까지 보인다 (001 FR-010, ui-design 7장) */
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }: { children: React.ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const nextId = useRef(0);

  const close = useCallback((id: number) => setToasts((items) => items.filter((item) => item.id !== id)), []);
  const show = useMemo<ShowToast>(() => {
    const add = (toOpen: (id: number) => ToastItem) => {
      const id = nextId.current++;
      setToasts((items) => [...items, toOpen(id)]);
      return id;
    };
    const addShort = (toOpen: (id: number) => ToastItem) => {
      const id = add(toOpen);
      setTimeout(() => close(id), SHORT_MS);
    };
    return {
      success: (message) => addShort((id) => ({ id, kind: 'success', message })),
      error: (message) => void add((id) => ({ id, kind: 'error', message })),
      arrived: (message, link) => addShort((id) => ({ id, kind: 'arrived', message, link })),
    };
  }, [close]);

  return (
    <ToastContext value={show}>
      {children}
      <div className="pointer-events-none fixed inset-x-4 bottom-20 z-50 flex flex-col gap-2 md:inset-x-auto md:right-6 md:bottom-[var(--toast-bottom,24px)] md:w-90">
        {/* 넷 이상이면 최근 것부터 보이고, 닫으면 앞의 것이 나타남 */}
        {toasts.slice(-MAX_VISIBLE).map((toast) => (
          <div
            key={toast.id}
            role={toast.kind === 'error' ? 'alert' : 'status'}
            className="pointer-events-auto rounded-control border border-divider bg-card shadow-floating"
          >
            {toast.kind === 'arrived' ? (
              <ArrivedToast message={toast.message} link={toast.link} onClose={() => close(toast.id)} />
            ) : (
              <div className={CONTENT}>
                {toast.kind === 'error' ? (
                  <CircleAlert aria-hidden className="size-5 shrink-0 text-error" />
                ) : (
                  <CircleCheck aria-hidden className="size-5 shrink-0 text-success" />
                )}
                <p className="min-w-0 flex-1 break-words">{toast.message}</p>
                {toast.kind === 'error' && (
                  <button
                    type="button"
                    aria-label="닫기"
                    onClick={() => close(toast.id)}
                    className="-m-2 p-2 text-text-muted"
                  >
                    <X aria-hidden className="size-5" />
                  </button>
                )}
              </div>
            )}
          </div>
        ))}
      </div>
    </ToastContext>
  );
}

type ArrivedToastProps = { message: string; link: ToastLink; onClose: () => void };

/** 안내 전체가 링크인 도착한 알림. 링크라야 저장하지 않은 입력의 이탈 경고가 먼저 뜬다 (009 screens 2장) */
function ArrivedToast({ message, link: { href, hash, onOpen }, onClose }: ArrivedToastProps) {
  const router = useRouter();
  return (
    <Link
      href={href + hash}
      className={CONTENT}
      onClick={(event) => {
        // 새 탭으로 여는 누르기는 새 탭의 화면이 주소의 값을 보고 처리함
        if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) {
          return;
        }
        event.preventDefault();
        onOpen();
        onClose();
        router.push(href);
      }}
    >
      <Bell aria-hidden className="size-5 shrink-0 text-info" />
      <span className="line-clamp-2 min-w-0 flex-1 wrap-anywhere">{message}</span>
    </Link>
  );
}
