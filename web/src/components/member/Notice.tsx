import { Info } from 'lucide-react';

/** 화면 안에 남아 있는 안내 상자 */
export function Notice({ children }: { children: React.ReactNode }) {
  return (
    <div role="status" className="flex items-start gap-2 rounded-control bg-surface px-4 py-3">
      <Info aria-hidden className="mt-px size-5 shrink-0 text-info" />
      <div className="min-w-0 flex-1">{children}</div>
    </div>
  );
}
