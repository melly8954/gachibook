'use client';

import { X } from 'lucide-react';
import { useLayoutEffect, useRef, useState } from 'react';

import { Button } from '@/components/ui/Button';

import type { AppliedCondition } from './AppliedConditions';
import { filterChipClass } from './FilterMenu';
import { fitCount } from './fitCount';

const GAP = 8;

type ListConditionsProps = {
  conditions: AppliedCondition[];
  /** 없으면 초기화 버튼을 두지 않는다 */
  onReset?: () => void;
};

/** 손님 목록의 적용 중인 조건. 한 줄에 넘치는 것은 접어 두고, 초기화 버튼은 늘 줄 끝에 남긴다 (001 FR-019) */
export function ListConditions({ conditions, onReset }: ListConditionsProps) {
  const row = useRef<HTMLDivElement>(null);
  const sizes = useRef<HTMLDivElement>(null);
  const [isOpen, setOpen] = useState(false);
  const [fit, setFit] = useState(Infinity);
  const labels = conditions.map(({ label }) => label).join('\n');

  const hasReset = onReset !== undefined;
  useLayoutEffect(() => {
    const measure = () => {
      // 화면에 놓이지 않아 폭이 0이면 잴 수 없음
      if (row.current?.clientWidth && sizes.current) {
        const widths = [...sizes.current.children].map((child) => child.getBoundingClientRect().width);
        // 뒤의 둘은 "+N개 더"와 "조건 초기화"
        const [more, reset] = widths.splice(-2);
        setFit(fitCount(widths, row.current.clientWidth - (hasReset ? reset + GAP : 0), more, GAP));
      }
    };
    measure();
    window.addEventListener('resize', measure);
    // 글꼴이 늦게 오면 폭이 달라짐
    void document.fonts?.ready.then(measure);
    return () => window.removeEventListener('resize', measure);
  }, [labels, hasReset]);

  if (conditions.length === 0 && !hasReset) {
    return null;
  }
  const hiddenCount = Math.max(conditions.length - fit, 0);
  const reset = onReset && (
    <Button variant="text" onClick={onReset}>
      조건 초기화
    </Button>
  );
  return (
    <div ref={row} className={`relative flex items-center gap-2 ${isOpen ? 'flex-wrap' : ''}`}>
      {(isOpen ? conditions : conditions.slice(0, fit)).map(({ label, onRemove }) => (
        <button
          key={label}
          type="button"
          aria-label={`${label} 해제`}
          onClick={onRemove}
          // 조건 하나가 줄보다 길 때만 줄임
          className={`${filterChipClass(true)} max-w-full ${fit === 1 ? 'min-w-0 shrink!' : ''}`}
        >
          <span className="truncate">{label}</span>
          <X aria-hidden className="size-4 shrink-0" />
        </button>
      ))}
      {hiddenCount > 0 && (
        <button type="button" aria-expanded={isOpen} onClick={() => setOpen(!isOpen)} className={filterChipClass(false)}>
          {isOpen ? '접기' : `+${hiddenCount}개 더`}
        </button>
      )}
      {reset}
      {/* 폭을 재는 데만 쓰는 보이지 않는 줄 */}
      <div className="invisible absolute inset-x-0 h-0 overflow-hidden" aria-hidden inert>
        <div ref={sizes} className="flex w-max gap-2">
          {conditions.map(({ label }) => (
            <span key={label} className={filterChipClass(true)}>
              {label}
              <X className="size-4" />
            </span>
          ))}
          <span className={filterChipClass(false)}>{`+${conditions.length}개 더`}</span>
          <span className="shrink-0 px-5 font-bold">조건 초기화</span>
        </div>
      </div>
    </div>
  );
}

/** 손님 목록의 결과 건수 (007 C-02) */
export const ResultCount = ({ value }: { value: number }) => (
  <p className="text-text-muted">{`${value.toLocaleString('ko-KR')}개`}</p>
);
