'use client';

import { Minus, Plus } from 'lucide-react';
import { useId } from 'react';

import { Button } from '@/components/ui/Button';

type PeopleStepperProps = {
  value: number;
  /** 고를 수 있는 가장 많은 인원. 가장 적은 인원은 1명이다 */
  max: number;
  /** 칸 이름 옆의 보조 글자. 고를 수 있는 범위를 적는다. 없으면 이름과 버튼을 한 줄에 둔다 */
  hint?: string;
  disabled?: boolean;
  onChange: (value: number) => void;
};

/** 인원 고르기 (ui-design 8장 "수 고르기") */
export function PeopleStepper({ value, max, hint, disabled = false, onChange }: PeopleStepperProps) {
  const id = useId();
  return (
    <div
      role="group"
      aria-labelledby={`${id}-label`} aria-describedby={hint && `${id}-hint`}
      className={`flex gap-2 ${hint ? 'flex-col' : 'items-center justify-between'}`}
    >
      <div className="flex flex-wrap items-baseline gap-x-2">
        <span id={`${id}-label`} className="font-bold">
          인원
        </span>
        {hint && (
          <span id={`${id}-hint`} className="text-caption text-text-muted">
            {hint}
          </span>
        )}
      </div>
      <div className="flex items-center gap-4">
        <Button
          aria-label="한 명 빼기"
          className="w-12 px-0!"
          disabled={disabled || value <= 1}
          onClick={() => onChange(value - 1)}
        >
          <Minus aria-hidden className="size-5" />
        </Button>
        <output aria-live="polite" className="min-w-10 text-center text-subtitle tabular-nums">
          {value}명
        </output>
        <Button
          aria-label="한 명 더하기"
          className="w-12 px-0!"
          disabled={disabled || value >= max}
          onClick={() => onChange(value + 1)}
        >
          <Plus aria-hidden className="size-5" />
        </Button>
      </div>
    </div>
  );
}
