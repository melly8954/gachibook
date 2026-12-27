'use client';

import { TextField } from '@/components/form/fields';

// 연도를 여섯 자리까지 받는 브라우저의 칸을 네 자리로 줄임
const LAST = '9998-12-31T23:59';

/** 배너와 추천의 노출 기간 칸 (010 A-16, A-17) */
export function PeriodFields() {
  return (
    <div className="grid max-w-[520px] grid-cols-2 items-start gap-3">
      <TextField name="startsAt" label="노출 시작" type="datetime-local" max={LAST} required />
      <TextField name="endsAt" label="노출 끝" type="datetime-local" max={LAST} required hint="이 시각부터 보이지 않습니다." />
    </div>
  );
}
