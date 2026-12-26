'use client';

import { useWatch } from 'react-hook-form';

import { TextAreaField, TextField } from '@/components/form/fields';
import { SegmentField } from '@/components/form/SegmentField';
import { HOST_KIND_LABELS } from '@/lib/host/labels';
import { INTRO_MAX_LENGTH } from '@/lib/host/schema';

/** 입점 신청(C-14)과 호스트 프로필(H-09)이 함께 쓰는 호스트 정보 칸. `children`은 구분 다음에 둘 칸이다 */
export function HostInfoFields({ children }: { children?: React.ReactNode }) {
  const kind = useWatch({ name: 'kind' }) as keyof typeof HOST_KIND_LABELS;
  const intro = useWatch({ name: 'intro' }) as string;
  return (
    <>
      <SegmentField name="kind" label="구분" options={HOST_KIND_LABELS} className="max-w-60" />
      {children}
      <TextAreaField
        name="intro"
        label="소개"
        rows={5}
        required
        hint={`${[...intro.trim()].length.toLocaleString('ko-KR')} / ${INTRO_MAX_LENGTH.toLocaleString('ko-KR')}자`}
      />
      <TextField
        name="phone"
        label="연락처"
        type="tel"
        format="phone"
        autoComplete="tel"
        placeholder="02-123-4567"
        required
        hint="예약이 확정된 손님에게 보여요."
      />
      {/* 005 FR-001: 사업자 정보는 사업자만 입력 */}
      {kind === 'BUSINESS' && (
        <>
          <TextField name="businessName" label="상호" autoComplete="organization" required />
          <TextField
            name="businessNumber"
            label="사업자등록번호"
            format="businessNumber"
            placeholder="123-45-67890"
            required
            hint="상호와 사업자등록번호는 손님에게 보이지 않아요."
          />
        </>
      )}
    </>
  );
}
