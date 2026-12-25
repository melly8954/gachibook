'use client';

import { X } from 'lucide-react';

import { Button } from '@/components/ui/Button';
import { useArea } from '@/lib/area/AreaProvider';

export type AppliedCondition = {
  /** 예: 상태: 신청됨 */
  label: string;
  onRemove: () => void;
};

type AppliedConditionsProps = {
  conditions: AppliedCondition[];
  /** 없으면 처음 조건 그대로라 초기화 버튼을 두지 않는다 */
  onReset?: () => void;
  totalElements: number;
  sortLabel: string;
  /** 정렬 바꾸기 */
  children?: React.ReactNode;
};

/** 목록 위의 적용 중인 조건, 정렬, 결과 건수 (001 FR-019) */
export function AppliedConditions({ conditions, onReset, totalElements, sortLabel, children }: AppliedConditionsProps) {
  const { isManage } = useArea();
  return (
    <div className="mb-4 flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
      <div className="flex flex-wrap items-center gap-2">
        {conditions.map(({ label, onRemove }) => (
          <button
            key={label}
            type="button"
            aria-label={`${label} 해제`}
            onClick={onRemove}
            className={`relative inline-flex items-center gap-1 rounded-pill border border-primary-fill bg-selected px-3 text-label text-selected-text ${isManage ? 'h-7' : 'h-9 after:absolute after:inset-x-0 after:-inset-y-1.5'}`}
          >
            {label}
            <X aria-hidden className="size-4" />
          </button>
        ))}
        {onReset && (
          <Button variant="text" onClick={onReset}>
            조건 초기화
          </Button>
        )}
      </div>
      <div className="flex items-center gap-3">
        <p className="text-text-muted">{`${totalElements.toLocaleString('ko-KR')}건 · ${sortLabel}`}</p>
        {children}
      </div>
    </div>
  );
}
