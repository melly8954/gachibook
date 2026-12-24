import { Inbox, type LucideIcon } from 'lucide-react';

type EmptyStateProps = {
  icon?: LucideIcon;
  /** 비어 있는 이유 */
  message: string;
  /** 다음에 할 수 있는 일의 버튼 */
  action?: React.ReactNode;
};

/** 빈 목록 안내 (001 FR-013) */
export function EmptyState({ icon: Icon = Inbox, message, action }: EmptyStateProps) {
  return (
    <div className="flex flex-col items-center gap-4 py-16 text-center">
      <Icon aria-hidden className="size-12 text-text-muted" />
      <p>{message}</p>
      {action}
    </div>
  );
}
