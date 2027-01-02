'use client';

import type { components } from '@gachibook/api-types';
import {
  ApiClientError,
  bodyImageIds,
  formatAdminDateTime,
  NOTICE_AUDIENCE_LABELS,
  STATUS_LABELS,
} from '@gachibook/shared';
import { ImagePlus } from 'lucide-react';
import { useDeferredValue, useMemo, useRef, useState } from 'react';
import { useFormContext, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { AppForm } from '@/components/form/AppForm';
import { CheckboxField, TextAreaField, TextField } from '@/components/form/fields';
import { SaveBar } from '@/components/form/SaveBar';
import { SegmentField } from '@/components/form/SegmentField';
import { SubmitButton } from '@/components/form/SubmitButton';
import type { UploadedImage } from '@/components/image/useImageUpload';
import { RichText } from '@/components/richText/RichText';
import { Button, ButtonLink } from '@/components/ui/Button';

import { NOTICES_PATH, type AdminNotice } from './adminNotice';
import { ImageInsertDialog } from './ImageInsertDialog';
import { NoticeAlertInfo } from './NoticeAlertInfo';

type NoticeRequest = components['schemas']['NoticeForm'];

// 서버의 Notice, NoticeImages와 같은 값
const TITLE_MAX_LENGTH = 100;
const BODY_MAX_LENGTH = 50_000;
const MAX_IMAGES = 10;

const MODES = { DRAFT: '작성 중', NOW: '지금 게시', SCHEDULED: '게시 예약' };

// 서버처럼 이모지도 한 글자로 셈
const within = (max: number) => (text: string) => [...text].length <= max;

const schema = z.object({
  title: z
    .string()
    .refine((text) => text.trim() !== '', '제목을 입력하십시오.')
    .refine((text) => within(TITLE_MAX_LENGTH)(text.trim()), `제목은 ${TITLE_MAX_LENGTH}자까지 쓸 수 있습니다.`),
  body: z
    .string()
    .refine((text) => text.trim() !== '', '본문을 입력하십시오.')
    .refine(within(BODY_MAX_LENGTH), `본문은 ${BODY_MAX_LENGTH.toLocaleString('ko-KR')}자까지 쓸 수 있습니다.`)
    .refine((text) => bodyImageIds(text).length <= MAX_IMAGES, `이미지는 ${MAX_IMAGES}장까지 넣을 수 있습니다.`),
  audience: z.enum(['ALL', 'HOST']),
  pinned: z.boolean(),
  operational: z.boolean(),
  // 지금보다 뒤인지는 서버가 확인함
  publish: z
    .object({ mode: z.enum(['DRAFT', 'NOW', 'SCHEDULED']), date: z.string(), time: z.string() })
    .refine(({ mode, date, time }) => mode !== 'SCHEDULED' || (date && time), {
      path: ['date'],
      message: '게시 시각을 고르십시오.',
    }),
});
export type NoticeValues = z.infer<typeof schema>;

const NEW_VALUES: NoticeValues = {
  title: '',
  body: '',
  audience: 'ALL',
  pinned: false,
  operational: false,
  publish: { mode: 'DRAFT', date: '', time: '' },
};

/** 저장한 공지를 채운 양식의 값. 게시 시각은 기기 시간대와 관계없이 한국 시각이다 */
export function toNoticeValues(notice: AdminNotice): NoticeValues {
  const { title, body, audience, pinned, operational, status, publishAt } = notice;
  const [date, time] = status === 'SCHEDULED' && publishAt ? formatAdminDateTime(publishAt).split(' ') : ['', ''];
  return {
    title,
    body,
    audience,
    pinned,
    operational,
    publish: { mode: status === 'SCHEDULED' ? 'SCHEDULED' : 'DRAFT', date, time },
  };
}

/** 010 FR-003: 게시 전인 공지만 게시 시각을 바꾸거나 삭제할 수 있음 */
export const isUnpublished = ({ status }: Pick<AdminNotice, 'status'>) => status === 'DRAFT' || status === 'SCHEDULED';

export const noticeStatusLabel = (status: string) => (STATUS_LABELS.notice as Record<string, string>)[status] ?? status;

const toPublish = ({ mode, date, time }: NoticeValues['publish']): NoticeRequest['publish'] =>
  mode === 'SCHEDULED' ? { mode, at: `${date}T${time}:00+09:00` } : { mode };

type NoticeFormProps = {
  /** 고칠 공지. 없으면 새 공지다 */
  notice?: AdminNotice;
  onSave: (request: Omit<NoticeRequest, 'version'>) => Promise<NoticeValues | void>;
  onReload?: () => Promise<NoticeValues>;
};

/** A-19 공지의 등록과 수정 양식 (010 FR-003) */
export function NoticeForm({ notice, onSave, onReload }: NoticeFormProps) {
  const unpublished = !notice || isUnpublished(notice);
  return (
    <AppForm
      schema={schema}
      defaultValues={notice ? toNoticeValues(notice) : NEW_VALUES}
      statusLabel={noticeStatusLabel}
      onReload={onReload}
      onSubmit={async ({ publish, ...values }) => {
        try {
          return await onSave({ ...values, publish: unpublished ? toPublish(publish) : null });
        } catch (error) {
          throw toPublishField(error);
        }
      }}
    >
      <div className="flex flex-col gap-5 rounded-admin-card border border-divider bg-card p-5">
        <TextField name="title" label="제목" required />
        <div className="grid grid-cols-2 gap-5">
          <SegmentField name="audience" label="대상" required options={NOTICE_AUDIENCE_LABELS} className="max-w-[280px]" />
          {unpublished ? (
            <PublishFields />
          ) : (
            <div className="flex flex-col gap-1.5">
              <p className="font-bold">게시 시각</p>
              <p className="flex h-9 items-center tabular-nums">
                {notice.publishAt && formatAdminDateTime(notice.publishAt)}
              </p>
              <p className="text-admin-caption text-text-muted">게시한 공지는 게시 시각을 바꿀 수 없습니다.</p>
            </div>
          )}
          <CheckboxField name="pinned" label="상단 고정" hint="목록의 맨 위에 먼저 보입니다." />
          <div className="flex flex-col gap-1.5">
            <CheckboxField
              name="operational"
              label="운영 안내"
              hint="서비스 이용에 필요한 안내에만 씁니다. 이벤트·홍보에는 쓰지 않습니다."
            />
            <NoticeAlertInfo published={unpublished ? undefined : notice} />
          </div>
        </div>
        <BodyFields savedImages={notice?.images} />
      </div>
      <SaveBar>
        <ButtonLink href={NOTICES_PATH}>취소</ButtonLink>
        <SubmitButton>저장</SubmitButton>
      </SaveBar>
    </AppForm>
  );
}

function PublishFields() {
  const mode = useWatch<NoticeValues, 'publish.mode'>({ name: 'publish.mode' });
  return (
    <div className="flex flex-col gap-3">
      <SegmentField name="publish.mode" label="게시" required options={MODES} className="max-w-[360px]" />
      {mode === 'SCHEDULED' && (
        <div className="grid max-w-[360px] grid-cols-2 items-start gap-3">
          <TextField name="publish.date" label="게시 날짜" type="date" required />
          <ScheduledTime />
        </div>
      )}
    </div>
  );
}

function ScheduledTime() {
  const { formState, trigger } = useFormContext<NoticeValues>();
  return (
    <TextField
      name="publish.time"
      label="게시 시각"
      type="time"
      required
      // 날짜 칸에 보인 게시 시각의 오류를 함께 다시 확인
      onChange={() => formState.isSubmitted && void trigger('publish.date')}
    />
  );
}

/** 본문 칸과 미리보기. 이미지는 커서 자리에 넣는다 (010 research R6) */
function BodyFields({ savedImages = [] }: { savedImages?: UploadedImage[] }) {
  const { getValues, setValue } = useFormContext<NoticeValues>();
  const [uploaded, setUploaded] = useState<UploadedImage[]>([]);
  const [inserting, setInserting] = useState(false);
  const field = useRef<HTMLDivElement>(null);
  const images = useMemo(() => [...savedImages, ...uploaded], [savedImages, uploaded]);

  const insert = (image: UploadedImage, markdown: string) => {
    const input = field.current?.querySelector('textarea');
    const body = getValues('body');
    const at = input?.selectionEnd ?? body.length;
    const before = withBlankLine(body.slice(0, at)) + markdown;
    const after = body.slice(at).replace(/^\n+/, '');
    setUploaded((others) => [...others, image]);
    setValue('body', before + (after && `\n\n${after}`), { shouldDirty: true, shouldValidate: true });
    setInserting(false);
    // 창이 닫히며 초점이 버튼으로 돌아간 뒤에 옮김
    requestAnimationFrame(() => {
      input?.focus();
      input?.setSelectionRange(before.length, before.length);
    });
  };

  return (
    <div className="flex flex-col gap-3">
      <div>
        <Button onClick={() => setInserting(true)}>
          <ImagePlus aria-hidden className="size-4" />
          이미지 넣기
        </Button>
      </div>
      <div ref={field} className="grid grid-cols-2 gap-5">
        <TextAreaField
          name="body"
          label="본문"
          required
          rows={24}
          hint="마크다운으로 씁니다. 제목, 목록, 표, 굵게, 링크, 이미지만 표시됩니다."
        />
        <Preview images={images} />
      </div>
      <ImageInsertDialog open={inserting} onInsert={insert} onClose={() => setInserting(false)} />
    </div>
  );
}

// 제목이나 글에 붙으면 이미지로 읽히지 않을 수 있어 따로 문단으로 둠
const withBlankLine = (text: string) => (text.trim() ? `${text.replace(/\n+$/, '')}\n\n` : '');

function Preview({ images }: { images: UploadedImage[] }) {
  // 본문이 길어도 입력이 밀리지 않게 미리보기를 늦춰 그림
  const markdown = useDeferredValue(useWatch<NoticeValues, 'body'>({ name: 'body' }));
  // 서버가 찾지 못하는 표기의 사진은 게시한 글에 없으므로 미리보기에도 보이지 않음
  const shown = useMemo(() => {
    const ids = bodyImageIds(markdown);
    return images.filter(({ imageId }) => ids.includes(imageId));
  }, [images, markdown]);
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
            <RichText markdown={markdown} images={shown} />
          ) : (
            <p className="text-text-muted">본문을 쓰면 보일 모양이 여기에 나타납니다.</p>
          )}
        </div>
      </div>
    </div>
  );
}

/** 서버는 게시 시각을 한 값으로 받지만 화면은 날짜와 시각 칸으로 나누므로, 오류를 날짜 칸에 보인다 */
function toPublishField(error: unknown): unknown {
  if (!(error instanceof ApiClientError) || !error.fieldErrors || error.code === null) {
    return error;
  }
  const { code, message, details, traceId, fieldErrors } = error;
  return new ApiClientError(error.status, {
    code,
    message,
    details,
    traceId: traceId ?? '',
    fieldErrors: fieldErrors.map((item) => (item.field === 'publish.at' ? { ...item, field: 'publish.date' } : item)),
  });
}
