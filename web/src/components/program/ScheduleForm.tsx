'use client';

import type { components } from '@gachibook/api-types';
import { ApiClientError, formatAdminDateTime } from '@gachibook/shared';
import { Plus, X } from 'lucide-react';
import { useId } from 'react';
import { useFieldArray, useFormContext, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { Panel } from '@/components/admin/Panel';
import { AppForm, NOT_SAVED } from '@/components/form/AppForm';
import { FieldError, TextField } from '@/components/form/fields';
import { controlClass } from '@/components/form/fieldStyle';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { Button } from '@/components/ui/Button';
import type { ProgramDetail, ScheduleDetail } from '@/lib/host/programs';

type ScheduleRequest = components['schemas']['ScheduleForm'];

const COURSE_MIN_SESSIONS = 2;
const MAX_SESSIONS = 100;
const INT_MAX = 2_147_483_647;

/** 정원 칸. 업무상 상한은 없고 서버가 담을 수 있는 수까지 받는다 (006 data-model 1장) */
export const capacityField = z.string().refine((value) => {
  const entered = value.trim();
  return /^\d+$/.test(entered) && Number(entered) >= 1 && Number(entered) <= INT_MAX;
}, '정원은 1명 이상의 숫자로 입력해 주세요.');

// 회차의 순서, 겹침, 예약 마감, 1년 안인지는 서버가 확인해 회차마다 알려 줌
const schema = z.object({
  sessions: z.array(
    z
      .object({ date: z.string(), time: z.string() })
      .refine(({ date, time }) => date && time, { path: ['date'], message: '시작 일시를 입력해 주세요.' }),
  ),
  capacity: capacityField,
  version: z.number().nullable(),
});
export type ScheduleValues = z.infer<typeof schema>;

/** 저장한 일정을 채운 양식의 값. 일시는 기기 시간대와 관계없이 한국 시각이다 */
export const toScheduleValues = ({ sessions, capacity, version }: ScheduleDetail): ScheduleValues => ({
  sessions: sessions.map(({ startAt }) => {
    const [date, time] = formatAdminDateTime(startAt).split(' ');
    return { date, time };
  }),
  capacity: String(capacity),
  version,
});

/** 복사해서 등록할 양식의 값. 날짜는 비운다 (006 FR-004) */
export const toCopiedValues = (schedule: ScheduleDetail): ScheduleValues => {
  const { sessions, capacity } = toScheduleValues(schedule);
  return { sessions: sessions.map(({ time }) => ({ date: '', time })), capacity, version: null };
};

const newValues = (type: ProgramDetail['type']): ScheduleValues => ({
  sessions: Array.from({ length: type === 'COURSE' ? COURSE_MIN_SESSIONS : 1 }, () => ({ date: '', time: '' })),
  capacity: '',
  version: null,
});

const toStartAt = ({ date, time }: ScheduleValues['sessions'][number]) => `${date}T${time}:00+09:00`;

type ScheduleFormProps = {
  type: NonNullable<ProgramDetail['type']>;
  durationMinutes: number;
  /** 첫 회차 시작 몇 시간 전에 예약을 마감하는지. 작성 중이면 비어 있을 수 있다 */
  bookingCloseHours: ProgramDetail['bookingCloseHours'];
  /** 없으면 빈 양식 */
  defaultValues?: ScheduleValues;
  /** 활성 예약이 있어 회차 일시를 바꿀 수 없음 (006 FR-007) */
  sessionsLocked?: boolean;
  submitLabel: string;
  submitDisabled?: boolean;
  /** 저장 버튼 옆에 둘 다른 동작 */
  children?: React.ReactNode;
  /** 저장. 화면을 떠나며 직접 안내했으면 NOT_SAVED를 돌려준다 */
  onSave: (form: ScheduleRequest) => Promise<void | typeof NOT_SAVED>;
  onReload?: () => Promise<ScheduleValues>;
};

/** H-06 일정 등록과 수정 (006 FR-002, FR-004) */
export function ScheduleForm({
  type,
  durationMinutes,
  bookingCloseHours,
  defaultValues = newValues(type),
  sessionsLocked = false,
  submitLabel,
  submitDisabled,
  children,
  onSave,
  onReload,
}: ScheduleFormProps) {
  return (
    <AppForm
      schema={schema}
      defaultValues={defaultValues}
      onReload={onReload}
      onSubmit={async ({ sessions, capacity, version }) => {
        try {
          return await onSave({
            sessions: sessions.map((session) => ({ startAt: toStartAt(session) })),
            capacity: Number(capacity),
            ...(version !== null && { version }),
          });
        } catch (error) {
          throw toSessionField(error);
        }
      }}
    >
      <Panel title="회차">
        <p className="text-text-muted">
          {sessionsLocked ? (
            '진행 중인 예약이 있어 회차 일시를 바꿀 수 없어요. 정원만 고칠 수 있어요.'
          ) : (
            <>
              {type === 'COURSE' && '과정형 프로그램이라 회차를 2개 이상 넣어요. '}첫 회차는 지금부터 1년 안이어야 해요.
              {/* 006 FR-004: 판단과 등록할 수 있는 시각의 안내는 서버가 함 */}
              {Boolean(bookingCloseHours) &&
                ` 예약을 시작 ${bookingCloseHours}시간 전에 마감하므로, 그보다 더 뒤에 시작해야 등록할 수 있어요.`}
            </>
          )}
        </p>
        <Sessions type={type} durationMinutes={durationMinutes} locked={sessionsLocked} />
      </Panel>
      <Panel title="정원">
        <div className="max-w-[420px]">
          <TextField
            name="capacity"
            label="정원"
            inputMode="numeric"
            required
            action={<span className="shrink-0 self-center text-text-muted">명</span>}
          />
        </div>
      </Panel>
      <SaveBar>
        {children}
        <SubmitButton disabled={submitDisabled}>{submitLabel}</SubmitButton>
      </SaveBar>
    </AppForm>
  );
}

type SessionsProps = Pick<ScheduleFormProps, 'type' | 'durationMinutes'> & { locked: boolean };

function Sessions({ type, durationMinutes, locked }: SessionsProps) {
  const { getValues, getFieldState, formState } = useFormContext<ScheduleValues>();
  const { fields, append, remove } = useFieldArray<ScheduleValues, 'sessions'>({ name: 'sessions' });
  const listError = getFieldState('sessions', formState).error;
  const message = listError?.message ?? listError?.root?.message;
  return (
    <>
      <ol className="flex flex-col gap-3">
        {fields.map(({ id }, index) => (
          <SessionRow
            key={id}
            index={index}
            durationMinutes={durationMinutes}
            locked={locked}
            onRemove={type === 'COURSE' && !locked ? () => remove(index) : undefined}
            removable={fields.length > COURSE_MIN_SESSIONS}
          />
        ))}
      </ol>
      {message && <FieldError id="sessions-error">{message}</FieldError>}
      {type === 'COURSE' && !locked && (
        <div>
          <Button
            disabled={fields.length >= MAX_SESSIONS}
            // 같은 시각에 되풀이하는 과정이 많아 앞 회차의 시각을 채워 둠.
            // 새 칸으로 포커스를 옮기면, 이어서 누를 때 빈 칸의 오류가 나타나 버튼이 밀리고 클릭이 사라진다
            onClick={() =>
              append({ date: '', time: getValues('sessions').at(-1)?.time ?? '' }, { shouldFocus: false })
            }
          >
            <Plus aria-hidden className="size-4" />
            회차 추가
          </Button>
        </div>
      )}
    </>
  );
}

type SessionRowProps = {
  index: number;
  durationMinutes: number;
  locked: boolean;
  onRemove?: () => void;
  removable: boolean;
};

function SessionRow({ index, durationMinutes, locked, onRemove, removable }: SessionRowProps) {
  const errorId = useId();
  const { register, getFieldState, formState } = useFormContext<ScheduleValues>();
  const session = useWatch<ScheduleValues, `sessions.${number}`>({ name: `sessions.${index}` });
  const error = getFieldState(`sessions.${index}.date`, formState).error?.message;
  const name = `${index + 1}회차`;
  const control = {
    disabled: locked,
    'aria-required': true,
    'aria-invalid': error ? true : undefined,
    'aria-describedby': error ? errorId : undefined,
  };
  return (
    <li className="flex flex-col gap-1.5">
      <div className="flex items-center gap-2">
        <span className="w-14 font-bold">{name}</span>
        <span className="w-48">
          <input
            type="date"
            aria-label={`${name} 날짜`}
            {...control}
            {...register(`sessions.${index}.date`)}
            className={controlClass(true)}
          />
        </span>
        <span className="w-36">
          <input
            type="time"
            aria-label={`${name} 시작 시각`}
            {...control}
            // 날짜 칸에 보인 일시의 오류를 함께 다시 확인
            {...register(`sessions.${index}.time`, { deps: [`sessions.${index}.date`] })}
            className={controlClass(true)}
          />
        </span>
        <span className="text-text-muted tabular-nums">{endLabel(session, durationMinutes)}</span>
        {onRemove && (
          <button
            type="button"
            aria-label={`${name} 지우기`}
            disabled={!removable}
            onClick={onRemove}
            className="rounded-admin-control p-2 text-text-muted disabled:text-text-disabled"
          >
            <X aria-hidden className="size-5" />
          </button>
        )}
      </div>
      {error && <FieldError id={errorId}>{error}</FieldError>}
    </li>
  );
}

/** 입력 중인 회차의 끝 시각. 저장한 일정의 끝 시각은 서버가 준다 (006 research R4) */
function endLabel(session: ScheduleValues['sessions'][number] | undefined, durationMinutes: number): string {
  if (!session?.date || !session.time) {
    return '';
  }
  const start = new Date(toStartAt(session));
  if (Number.isNaN(start.getTime())) {
    return '';
  }
  const end = formatAdminDateTime(new Date(start.getTime() + durationMinutes * 60_000).toISOString());
  const [date, time] = end.split(' ');
  return `${date === session.date ? time : end}에 끝나요`;
}

/** 서버는 회차의 일시를 한 값으로 받지만 화면은 날짜와 시각 칸으로 나누므로, 오류를 날짜 칸에 보인다 */
function toSessionField(error: unknown): unknown {
  if (!(error instanceof ApiClientError) || !error.fieldErrors || error.code === null) {
    return error;
  }
  const { code, message, details, traceId, fieldErrors } = error;
  return new ApiClientError(error.status, {
    code,
    message,
    details,
    traceId: traceId ?? '',
    fieldErrors: fieldErrors.map(({ field, message }) => ({ field: field.replace(/\.startAt$/, '.date'), message })),
  });
}
