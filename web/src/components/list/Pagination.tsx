import { ChevronLeft, ChevronRight } from 'lucide-react';

const VISIBLE_PAGES = 5;

type PaginationProps = { page: number; totalPages: number; onChange: (page: number) => void };

/** 관리 목록의 페이지 번호 */
export function Pagination({ page, totalPages, onChange }: PaginationProps) {
  const first = Math.max(1, Math.min(page - Math.floor(VISIBLE_PAGES / 2), totalPages - VISIBLE_PAGES + 1));
  const pages = Array.from({ length: Math.min(VISIBLE_PAGES, totalPages) }, (_, index) => first + index);
  const buttonClass =
    'flex size-8 items-center justify-center rounded-admin-control disabled:text-text-disabled aria-[current]:bg-selected aria-[current]:font-bold aria-[current]:text-selected-text';
  return (
    <nav aria-label="페이지" className="flex gap-1">
      <button
        type="button"
        aria-label="이전 쪽"
        disabled={page <= 1}
        onClick={() => onChange(page - 1)}
        className={buttonClass}
      >
        <ChevronLeft aria-hidden className="size-5" />
      </button>
      {pages.map((number) => (
        <button
          key={number}
          type="button"
          aria-label={`${number}쪽`}
          aria-current={number === page ? 'page' : undefined}
          onClick={() => onChange(number)}
          className={buttonClass}
        >
          {number}
        </button>
      ))}
      <button
        type="button"
        aria-label="다음 쪽"
        disabled={page >= totalPages}
        onClick={() => onChange(page + 1)}
        className={buttonClass}
      >
        <ChevronRight aria-hidden className="size-5" />
      </button>
    </nav>
  );
}
