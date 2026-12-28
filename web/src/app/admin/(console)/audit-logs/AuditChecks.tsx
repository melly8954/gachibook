'use client';

import type { components } from '@gachibook/api-types';
import { formatAdminDateTime } from '@gachibook/shared';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery } from '@tanstack/react-query';
import { TriangleAlert } from 'lucide-react';
import { useState } from 'react';
import { FormProvider, useForm } from 'react-hook-form';
import { z } from 'zod';

import { LongText } from '@/components/admin/Panel';
import { Dialog } from '@/components/feedback/Dialog';
import { TextAreaField } from '@/components/form/fields';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { useUnsavedInput } from '@/lib/api/ApiProvider';
import { apiFetch } from '@/lib/api/client';
import { useProcess } from '@/lib/api/useProcess';

import { ACTION_LOGS_API } from './auditParts';

type Month = components['schemas']['AuditCheckMonth'];

const API = '/api/admin/audit-checks';
const MEMO_MAX_LENGTH = 500;
const schema = z.object({
  memo: z
    .string()
    .trim()
    // 서버와 같이 글자 단위로 셈
    .refine((memo) => [...memo].length <= MEMO_MAX_LENGTH, `메모는 ${MEMO_MAX_LENGTH}자까지 입력하십시오.`),
});

/** 2026-11을 2026년 11월로 */
const monthLabel = (month: string) => `${month.slice(0, 4)}년 ${Number(month.slice(5))}월`;

/** 달마다 하는 운영 기록의 점검 (012 FR-011) */
export function AuditChecks() {
  const query = useQuery({
    queryKey: [API],
    queryFn: () => apiFetch<components['schemas']['AuditCheckMonths']>(API),
  });
  return (
    <QueryView query={query} section loading={null}>
      {({ months }) => months.length > 0 && <Months months={months} />}
    </QueryView>
  );
}

function Months({ months }: { months: Month[] }) {
  const [asking, setAsking] = useState<string | null>(null);
  const [shown, setShown] = useState<string | null>(null);
  const { run, pending } = useProcess<'check'>({
    // 점검도 작업 기록에 남음
    reload: [API, ACTION_LOGS_API],
    statusLabels: { CHECKED: '점검 완료' },
  });
  const unchecked = months.filter(({ checkedAt }) => checkedAt === null);
  const detail = months.find(({ month, checkedAt }) => month === shown && checkedAt !== null);

  const check = async (month: string, memo: string) => {
    await run('check', API, `${monthLabel(month)} 기록을 점검 완료로 표시했습니다.`, {
      json: { month, memo: memo || null },
    });
    // 짧은 안내는 열린 창 뒤에 가려지므로 실패해도 창을 닫음
    setAsking(null);
  };

  return (
    <section aria-label="월 점검" className="mb-5 flex flex-col gap-3">
      {unchecked.length > 0 && (
        <div className="flex flex-wrap items-center gap-3 rounded-admin-card bg-badge-yellow px-4 py-3 text-badge-yellow-text">
          <TriangleAlert aria-hidden className="size-5 shrink-0" />
          <p className="flex-1 font-bold">
            {`${unchecked.map(({ month }) => monthLabel(month)).join(', ')} 기록의 점검 완료 표시가 없습니다.`}
          </p>
          <div className="flex flex-wrap gap-2">
            {unchecked.map(({ month }) => (
              <Button key={month} onClick={() => setAsking(month)}>
                {`${monthLabel(month)} 점검 완료 표시`}
              </Button>
            ))}
          </div>
        </div>
      )}
      <div className="text-admin-caption">
        <ul aria-label="달별 점검 상태" className="flex flex-wrap items-center gap-x-4 gap-y-1">
          {months.map(({ month, checkedAt }) => (
            <li key={month}>
              {checkedAt === null ? (
                <span className="text-text-muted">{`${monthLabel(month)} 점검 안 함`}</span>
              ) : (
                <button
                  type="button"
                  aria-expanded={month === shown}
                  onClick={() => setShown(month === shown ? null : month)}
                  className="text-primary underline-offset-2 hover:underline"
                >
                  {`${monthLabel(month)} 점검 완료`}
                </button>
              )}
            </li>
          ))}
        </ul>
        {detail?.checkedAt && (
          <p className="mt-1">
            <LongText>
              {[detail.checkedBy, formatAdminDateTime(detail.checkedAt), detail.memo].filter(Boolean).join(' · ')}
            </LongText>
          </p>
        )}
      </div>
      {asking && (
        <CheckDialog
          key={asking}
          month={asking}
          pending={pending !== null}
          onConfirm={(memo) => void check(asking, memo)}
          onClose={() => setAsking(null)}
        />
      )}
    </section>
  );
}

type CheckDialogProps = {
  month: string;
  pending: boolean;
  onConfirm: (memo: string) => void;
  onClose: () => void;
};

function CheckDialog({ month, pending, onConfirm, onClose }: CheckDialogProps) {
  // 칸을 벗어날 때 검사하면 오류 문구가 생기며 버튼이 밀려 누르지 못하므로, 표시 버튼을 누를 때 검사
  const form = useForm({ resolver: zodResolver(schema), defaultValues: { memo: '' } });
  useUnsavedInput(form.formState.isDirty);
  return (
    <Dialog open title={`${monthLabel(month)} 점검 완료 표시`} onEscape={() => !pending && onClose()}>
      <FormProvider {...form}>
        <form noValidate onSubmit={(event) => void form.handleSubmit(({ memo }) => onConfirm(memo))(event)}>
          <p className="mt-2 mb-4 text-text-muted">
            이 달의 작업, 접근, 파기 기록을 확인했다고 표시합니다. 표시한 뒤에는 고칠 수 없습니다.
          </p>
          <TextAreaField
            name="memo"
            label="메모"
            hint={`선택 사항입니다. ${MEMO_MAX_LENGTH}자까지 쓸 수 있습니다. 개인정보를 적지 마십시오.`}
          />
          <div className="mt-5 flex justify-end gap-2">
            <Button onClick={onClose} disabled={pending}>
              닫기
            </Button>
            {/* 잃는 것이 없는 처리라 위험 버튼이 아님 (012 screens 2장) */}
            <Button type="submit" variant="primary" loading={pending}>
              점검 완료 표시
            </Button>
          </div>
        </form>
      </FormProvider>
    </Dialog>
  );
}
