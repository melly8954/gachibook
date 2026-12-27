'use client';

import { kstDateAfter, TERMS_KINDS } from '@gachibook/shared';
import { useDeferredValue, useSyncExternalStore } from 'react';
import { useFormContext, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { AppForm } from '@/components/form/AppForm';
import { SelectField, TextAreaField, TextField } from '@/components/form/fields';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { RichText } from '@/components/richText/RichText';
import { ButtonLink } from '@/components/ui/Button';

import { termsLabel } from './adminTerms';

// 003 FR-002: 시행일은 게시하거나 고친 날로부터 7일 뒤 이후
const NOTICE_DAYS = 7;
// 서버의 TermsVersion.BODY_MAX_LENGTH와 같은 값
const BODY_MAX_LENGTH = 50_000;

const firstDate = () => kstDateAfter(NOTICE_DAYS);
const dateHint = (date: string) => `시행일은 ${date}부터 고를 수 있습니다.`;

const schema = z.object({
  type: z.enum(TERMS_KINDS.map(({ type }) => type)),
  effectiveDate: z
    .string()
    .min(1, '시행일을 고르십시오.')
    // 양식을 연 채 자정을 넘길 수 있어 검사할 때마다 오늘을 다시 구함
    .refine((date) => date === '' || date >= firstDate(), { error: () => dateHint(firstDate()) }),
  body: z
    .string()
    .refine((text) => text.trim() !== '', '본문을 입력하십시오.')
    .max(BODY_MAX_LENGTH, `본문은 ${BODY_MAX_LENGTH.toLocaleString('ko-KR')}자까지 쓸 수 있습니다.`),
});
export type TermsValues = z.infer<typeof schema>;

type TermsFormProps = {
  defaultValues: TermsValues;
  onSubmit: (values: TermsValues) => Promise<void>;
  onReload?: () => Promise<TermsValues>;
  /** 등록한 뒤에는 종류를 바꿀 수 없다 */
  typeFixed?: boolean;
  submitLabel: string;
  cancelHref: string;
  /** 양식 위의 안내. 고른 종류에 따라 달라진다 */
  notice?: (type: TermsValues['type']) => React.ReactNode;
};

/** 약관 버전의 등록과 수정 양식. 본문 옆에 보기 화면과 같은 해석으로 미리보기를 둔다 (003 FR-002) */
export function TermsForm({ typeFixed = false, submitLabel, cancelHref, notice, ...form }: TermsFormProps) {
  // 서버가 그린 날짜와 다르면 min이 고쳐지지 않으므로 브라우저에서만 구함
  const minDate = useSyncExternalStore(subscribeNothing, firstDate, () => undefined);
  return (
    <AppForm schema={schema} {...form}>
      {notice && <FormNotice notice={notice} />}
      <div className="flex flex-col gap-5 rounded-admin-card border border-divider bg-card p-5">
        <div className="grid grid-cols-2 gap-5">
          {typeFixed ? (
            <div className="flex flex-col gap-1.5">
              <p className="font-bold">종류</p>
              <p className="flex h-9 items-center">{termsLabel(form.defaultValues.type)}</p>
            </div>
          ) : (
            <SelectField name="type" label="종류" required>
              {TERMS_KINDS.map(({ type, label }) => (
                <option key={type} value={type}>
                  {label}
                </option>
              ))}
            </SelectField>
          )}
          <TextField
            name="effectiveDate"
            label="시행일"
            type="date"
            required
            min={minDate}
            hint={`오늘부터 ${NOTICE_DAYS}일 뒤${minDate ? `(${minDate})` : ''}부터 고를 수 있습니다.`}
          />
        </div>
        <div className="grid grid-cols-2 gap-5">
          <TextAreaField
            name="body"
            label="본문"
            required
            rows={24}
            hint="마크다운으로 씁니다. 제목, 목록, 표, 굵게, 링크만 표시됩니다."
          />
          <Preview />
        </div>
      </div>
      <SaveBar>
        <ButtonLink href={cancelHref}>취소</ButtonLink>
        <SubmitButton>{submitLabel}</SubmitButton>
      </SaveBar>
    </AppForm>
  );
}

const subscribeNothing = () => () => undefined;

function FormNotice({ notice }: Required<Pick<TermsFormProps, 'notice'>>) {
  const { control } = useFormContext<TermsValues>();
  return notice(useWatch({ control, name: 'type' }));
}

function Preview() {
  const { control } = useFormContext<TermsValues>();
  // 본문이 길어도 입력이 밀리지 않게 미리보기를 늦춰 그림
  const markdown = useDeferredValue(useWatch({ control, name: 'body' }));
  return (
    <div className="flex min-w-0 flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        미리보기
      </p>
      {/* 높이는 옆의 본문 칸에 맞추고, 넘치는 내용은 안에서 스크롤 */}
      <div className="relative min-h-60 flex-1">
        <div
          role="region"
          aria-label="미리보기"
          tabIndex={0}
          className="absolute inset-0 overflow-y-auto rounded-admin-control border border-divider p-4"
        >
          {markdown.trim() ? (
            <RichText markdown={markdown} />
          ) : (
            <p className="text-text-muted">본문을 쓰면 손님에게 보일 모양이 여기에 나타납니다.</p>
          )}
        </div>
      </div>
    </div>
  );
}
