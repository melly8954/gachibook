'use client';

import { ListConditions } from './ListConditions';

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

/** 관리 화면의 목록 위에 두는 적용 중인 조건, 정렬, 결과 건수 (001 FR-019) */
export function AppliedConditions({ conditions, onReset, totalElements, sortLabel, children }: AppliedConditionsProps) {
  return (
    <div className="mb-4 flex items-start gap-4">
      <div className="min-w-0 flex-1">
        <ListConditions conditions={conditions} onReset={onReset} />
      </div>
      <div className="flex min-h-9 shrink-0 items-center gap-3">
        <p className="text-text-muted">{`${totalElements.toLocaleString('ko-KR')}건 · ${sortLabel}`}</p>
        {children}
      </div>
    </div>
  );
}
