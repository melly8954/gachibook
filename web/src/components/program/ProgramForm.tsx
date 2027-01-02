'use client';

import type { components } from '@gachibook/api-types';
import { ApiClientError, errorKind, PROGRAM_LABELS, STATUS_LABELS } from '@gachibook/shared';
import { TriangleAlert } from 'lucide-react';
import { useId, useRef, useState } from 'react';
import { useFormContext, useWatch, type UseFormReturn } from 'react-hook-form';
import { z } from 'zod';

import { StatusBadge } from '@/components/display/StatusBadge';
import { PROGRAM_TONES } from '@/components/display/programStatusTone';
import { currentStatus } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { AppForm, applySaved, snapshot, useFormId } from '@/components/form/AppForm';
import { FieldError, SelectField, TextAreaField, TextField } from '@/components/form/fields';
import { SaveBar } from '@/components/form/SaveBar';
import { SegmentField } from '@/components/form/SegmentField';
import { SubmitButton } from '@/components/form/SubmitButton';
import type { UploadedImage } from '@/components/image/useImageUpload';
import { PageHeader } from '@/components/layout/PageHeader';
import { SplitSection, SplitSections } from '@/components/layout/SplitSections';
import { Button, ButtonLink } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';
import { useArea } from '@/lib/area/AreaProvider';
import {
  GUEST_VISIBILITY_LABELS,
  programApi,
  PROGRAMS_API,
  PROGRAMS_PATH,
  schedulesPath,
  type ProgramDetail,
} from '@/lib/host/programs';

import { AddressDialog } from './AddressDialog';
import { ProgramImages } from './ProgramImages';

type Category = components['schemas']['PublicCategory'];

const MAX_IMAGES = 10;
const TITLE_MAX_LENGTH = 60;
const INTRO_MAX_LENGTH = 3000;
const SUPPLIES_MAX_LENGTH = 1000;

// 서버와 같이 앞뒤 공백을 빼고 글자 단위로 셈
const text = (max: number, tooLong: string) =>
  z.string().refine((value) => [...value.trim()].length <= max, tooLong);
// 가격은 쉼표가 붙은 채로 들어옴 (ui-design 8장 "입력 중 서식")
const digits = (value: string) => value.trim().replaceAll(',', '');
const count = (min: number, max: number, message: string) =>
  z.string().refine((value) => {
    const entered = digits(value);
    return !entered || (/^\d+$/.test(entered) && Number(entered) >= min && Number(entered) <= max);
  }, message);
// 서버가 담을 수 있는 가장 큰 수. 업무상 상한은 없음 (006 data-model 1장)
const INT_MAX = 2_147_483_647;

/**
 * 프로그램 양식의 값. 서버의 오류가 그 칸에 보이게 이름을 요청의 항목과 같게 둔다
 *
 * 작성 중에는 제목만 있으면 되고(006 FR-005), 공개에 필요한 항목은 서버가 확인한다.
 */
const schema = z.object({
  title: text(TITLE_MAX_LENGTH, '제목은 60자까지 쓸 수 있어요.').refine((value) => value.trim(), '제목을 입력해 주세요.'),
  intro: text(INTRO_MAX_LENGTH, '소개는 3,000자까지 쓸 수 있어요.'),
  categoryId: z.string(),
  roadAddress: z.string(),
  detailAddress: text(100, '상세 주소는 100자까지 쓸 수 있어요.'),
  imageIds: z.array(z.custom<UploadedImage>()),
  price: count(0, INT_MAX, '가격은 0원 이상의 숫자로 입력해 주세요.'),
  type: z.string(),
  level: z.string(),
  durationMinutes: count(1, 1440, '소요 시간은 1~1440분(24시간)으로 입력해 주세요.'),
  inclusions: text(SUPPLIES_MAX_LENGTH, '포함 사항은 1,000자까지 쓸 수 있어요.'),
  materials: text(SUPPLIES_MAX_LENGTH, '준비물은 1,000자까지 쓸 수 있어요.'),
  confirmMode: z.string(),
  maxPartySize: count(1, INT_MAX, '최대 인원은 1명 이상의 숫자로 입력해 주세요.'),
  bookingCloseHours: count(0, 168, '예약 마감은 0~168시간(7일) 전으로 입력해 주세요.'),
  version: z.number(),
});
type Values = z.infer<typeof schema>;
type Form = UseFormReturn<Values, unknown, Values>;

const NEW_PROGRAM: Values = {
  title: '',
  intro: '',
  categoryId: '',
  roadAddress: '',
  detailAddress: '',
  imageIds: [],
  price: '',
  type: '',
  level: '',
  durationMinutes: '',
  inclusions: '',
  materials: '',
  confirmMode: '',
  // 006 FR-009, FR-012: 등록할 때의 처음 값
  maxPartySize: '4',
  bookingCloseHours: '3',
  version: 0,
};

const toValues = (program: ProgramDetail): Values => ({
  title: program.title,
  intro: program.intro ?? '',
  categoryId: String(program.category?.id ?? ''),
  roadAddress: program.roadAddress ?? '',
  detailAddress: program.detailAddress ?? '',
  imageIds: program.images,
  price: program.price?.toLocaleString('ko-KR') ?? '',
  type: program.type ?? '',
  level: program.level ?? '',
  durationMinutes: String(program.durationMinutes ?? ''),
  inclusions: program.inclusions ?? '',
  materials: program.materials ?? '',
  confirmMode: program.confirmMode ?? '',
  maxPartySize: String(program.maxPartySize ?? ''),
  bookingCloseHours: String(program.bookingCloseHours ?? ''),
  version: program.version,
});

const toNumber = (value: string) => (value.trim() ? Number(digits(value)) : null);

const toRequest = (values: Values) => ({
  title: values.title,
  intro: values.intro || null,
  categoryId: toNumber(values.categoryId),
  roadAddress: values.roadAddress || null,
  detailAddress: values.detailAddress || null,
  imageIds: values.imageIds.map(({ imageId }) => imageId),
  price: toNumber(values.price),
  type: values.type || null,
  level: values.level || null,
  durationMinutes: toNumber(values.durationMinutes),
  inclusions: values.inclusions || null,
  materials: values.materials || null,
  confirmMode: values.confirmMode || null,
  maxPartySize: toNumber(values.maxPartySize),
  bookingCloseHours: toNumber(values.bookingCloseHours),
});

type ProgramFormProps = {
  /** 새로 등록하면 null */
  initial: ProgramDetail | null;
  categories: Category[];
  /** 활동 정지 중. 저장은 되지만 공개할 수 없다 (005 FR-003) */
  suspended: boolean;
  onCreated: (program: ProgramDetail) => void;
};

/** H-04 프로그램 등록과 수정 (006 FR-001~FR-003, FR-005, FR-009, FR-012) */
export function ProgramForm({ initial, categories, suspended, onCreated }: ProgramFormProps) {
  const toast = useToast();
  const [program, setProgram] = useState(initial);
  const [justPublished, setJustPublished] = useState(false);
  const publishing = useRef(false);

  const save = async (values: Values) => {
    const json = toRequest(values);
    const saved = program
      ? await apiFetch<ProgramDetail>(programApi(program.id), { method: 'PUT', json: { ...json, version: values.version } })
      : await apiFetch<ProgramDetail>(PROGRAMS_API, { method: 'POST', json });
    setProgram(saved);
    return saved;
  };

  const publish = async ({ id }: ProgramDetail, values: Values, form: Form) => {
    let version = values.version;
    if (form.formState.isDirty) {
      const submitted = snapshot(form);
      const saved = await save(values);
      // 공개가 거절되어도 저장은 된 것이므로 먼저 반영
      applySaved(form, toValues(saved), submitted);
      version = saved.version;
    }
    try {
      const published = await apiFetch<ProgramDetail>(`${programApi(id)}/publication`, { method: 'POST', json: { version } });
      setProgram(published);
      setJustPublished(true);
      toast.success('프로그램을 공개했어요.');
      return toValues(published);
    } catch (error) {
      if (error instanceof ApiClientError && error.code === 'PROGRAM_OPERATOR_HIDDEN') {
        // 화면을 연 뒤에 운영자가 비공개했으므로 사유를 보임
        const { reason } = (error.details ?? {}) as { reason?: string };
        setProgram((current) => current && { ...current, status: 'OPERATOR_HIDDEN', operatorHiddenReason: reason ?? null });
      }
      throw error;
    }
  };

  const submit = async (values: Values, form: Form) => {
    const publishNow = publishing.current;
    publishing.current = false;
    setJustPublished(false);
    if (program && publishNow) {
      return publish(program, values, form);
    }
    const saved = await save(values);
    toast.success('프로그램을 저장했어요.');
    if (!program) {
      onCreated(saved);
    }
    return toValues(saved);
  };

  const noUpcomingSchedule = program?.guestVisibility === 'NO_UPCOMING_SCHEDULE' || program?.hasSchedule === false;
  return (
    <AppForm
      schema={schema}
      defaultValues={program ? toValues(program) : NEW_PROGRAM}
      onSubmit={submit}
      onReload={async () => {
        const latest = await apiFetch<ProgramDetail>(programApi(program!.id));
        setProgram(latest);
        return toValues(latest);
      }}
      statusLabel={(status) => (STATUS_LABELS.program as Record<string, string>)[status] ?? status}
    >
      <div className="-mb-5">
        <PageHeader
          title={program?.title ?? '프로그램 등록'}
          back={{ href: PROGRAMS_PATH, label: '프로그램 관리' }}
          actions={
            <Actions
              program={program}
              suspended={suspended}
              onPublish={() => {
                publishing.current = true;
              }}
              onSave={() => {
                publishing.current = false;
              }}
              onChange={setProgram}
            />
          }
        />
      </div>
      {program?.status === 'OPERATOR_HIDDEN' && (
        <Banner>
          <p className="font-bold">운영자가 비공개 처리한 프로그램이에요.</p>
          <p className="wrap-anywhere whitespace-pre-line">사유: {program.operatorHiddenReason}</p>
          <p>운영자가 해제하면 다시 공개할 수 있어요.</p>
        </Banner>
      )}
      {program?.status === 'PUBLIC' && justPublished && noUpcomingSchedule && (
        <Banner action={<ButtonLink href={`${schedulesPath(program.id)}/new`}>일정 등록</ButtonLink>}>
          <p className="font-bold">공개했지만 예약 가능한 일정이 없어요.</p>
          <p>일정을 등록해야 손님이 목록과 검색에서 볼 수 있어요.</p>
        </Banner>
      )}
      <SplitSections>
        <SplitSection title="기본 정보" description="손님이 목록과 검색에서 가장 먼저 봐요.">
          <TitleField />
          <CategoryField categories={categories} current={program?.category ?? null} />
          <SegmentField
            name="type"
            label="유형"
            options={PROGRAM_LABELS.type}
            required
            disabled={program?.hasSchedule}
            hint={
              program?.hasSchedule
                ? '일정이 있어 유형을 바꿀 수 없어요. 일정을 모두 삭제하면 바꿀 수 있어요.'
                : '일정이 생긴 뒤에는 바꿀 수 없어요.'
            }
            className="max-w-80"
          />
          <LongTextField name="intro" label="소개" rows={6} max={INTRO_MAX_LENGTH} required />
        </SplitSection>
        <SplitSection title="사진과 장소" description="맨 앞 사진이 목록에 보여요. 상세 주소는 비워 둘 수 있어요.">
          <ImagesField />
          <AddressFields locked={program?.hasActiveBooking} />
        </SplitSection>
        <SplitSection title="가격과 예약" description="신청을 어떻게 받을지 정해요.">
          <div className="max-w-[420px]">
            <TextField
              name="price"
              label="1인당 가격"
              format="amount"
              required
              hint="0원이면 손님 화면에 무료로 보여요."
            />
          </div>
          <NumberField name="maxPartySize" label="1회 최대 인원" unit="명" hint="한 번에 신청할 수 있는 인원이에요." />
          <NumberField
            name="bookingCloseHours"
            label="예약 마감"
            unit="시간 전"
            hint="첫 회차 시작 0~168시간(7일) 전에 마감해요. 바꾸면 모든 예정 일정에 바로 적용돼요."
          />
          <SegmentField
            name="confirmMode"
            label="확정 방식"
            options={PROGRAM_LABELS.confirmMode}
            required
            hint="바꾸면 이후 들어오는 신청부터 적용돼요."
            className="max-w-80"
          />
        </SplitSection>
        <SplitSection title="상세" description="포함 사항과 준비물은 비워 둘 수 있어요.">
          <SegmentField name="level" label="난이도" options={PROGRAM_LABELS.level} required className="max-w-[420px]" />
          <NumberField
            name="durationMinutes"
            label="소요 시간"
            unit="분"
            disabled={program?.hasActiveBooking}
            hint={
              program?.hasActiveBooking
                ? '진행 중인 예약이 있어 소요 시간을 바꿀 수 없어요.'
                : '회차 하나의 시간이에요. 1~1440분(24시간)으로 입력해 주세요.'
            }
          />
          <LongTextField name="inclusions" label="포함 사항" rows={3} max={SUPPLIES_MAX_LENGTH} />
          <LongTextField name="materials" label="준비물" rows={3} max={SUPPLIES_MAX_LENGTH} />
        </SplitSection>
      </SplitSections>
    </AppForm>
  );
}

type ActionsProps = {
  program: ProgramDetail | null;
  suspended: boolean;
  onPublish: () => void;
  onSave: () => void;
  onChange: (program: ProgramDetail) => void;
};

/** 제목 줄의 상태와 일정 관리, 화면 아래 막대의 저장과 공개 */
function Actions({ program, suspended, onPublish, onSave, onChange }: ActionsProps) {
  const toast = useToast();
  const { copy } = useArea();
  const showActionError = useActionError();
  const form = useFormContext<Values>();
  const formId = useFormId();
  const { isSubmitting } = form.formState;
  const [pressed, setPressed] = useState<'save' | 'publish'>('save');
  const [unpublishing, setUnpublishing] = useState(false);

  /** 양식의 저장을 거치지 않고 바뀐 프로그램의 반영. 고치던 입력은 남긴다 */
  const adopt = (latest: ProgramDetail, knownVersion: number) => {
    onChange(latest);
    if (!form.formState.isDirty) {
      form.reset(toValues(latest));
    } else if (latest.version === knownVersion) {
      form.setValue('version', latest.version);
    }
  };

  const unpublish = async ({ id }: ProgramDetail) => {
    setUnpublishing(true);
    try {
      const latest = await apiFetch<ProgramDetail>(`${programApi(id)}/unpublication`, { method: 'POST' });
      // 비공개는 버전을 하나 올린다. 그보다 크면 다른 곳에서 고친 내용이 있으므로, 옛 버전을 남겨 다음 저장이 덮어쓰지 않게 함
      adopt(latest, form.getValues('version') + 1);
      toast.success('프로그램을 비공개로 바꿨어요.');
    } catch (error) {
      if (errorKind(error) !== 'alreadyProcessed') {
        showActionError(error);
        return;
      }
      const status = currentStatus(error as ApiClientError) as ProgramDetail['status'] | null;
      toast.error(copy.processedTitle + (status ? ` 현재 상태: ${STATUS_LABELS.program[status]}` : ''));
      await apiFetch<ProgramDetail>(programApi(id)).then(
        (latest) => adopt(latest, form.getValues('version')),
        showActionError,
      );
    } finally {
      setUnpublishing(false);
    }
  };

  if (!program) {
    return (
      <SaveBar>
        <SubmitButton>저장</SubmitButton>
      </SaveBar>
    );
  }
  const { status, guestVisibility } = program;
  return (
    <>
      <span className="mr-2 flex items-center gap-2">
        <StatusBadge tone={PROGRAM_TONES[status]} label={STATUS_LABELS.program[status]} />
        {guestVisibility && (
          <span className="text-admin-caption text-text-muted">{GUEST_VISIBILITY_LABELS[guestVisibility]}</span>
        )}
      </span>
      <ButtonLink href={schedulesPath(program.id)}>일정 관리</ButtonLink>
      <SaveBar>
        <Button
          type="submit"
          form={formId}
          variant={status === 'PUBLIC' ? 'primary' : 'secondary'}
          onClick={() => {
            setPressed('save');
            onSave();
          }}
          disabled={isSubmitting || unpublishing}
          loading={isSubmitting && pressed === 'save'}
        >
          저장
        </Button>
        {status === 'PUBLIC' ? (
          <Button onClick={() => void unpublish(program)} loading={unpublishing} disabled={isSubmitting}>
            비공개로 바꾸기
          </Button>
        ) : (
          <Button
            type="submit"
            form={formId}
            variant="primary"
            onClick={() => {
              setPressed('publish');
              onPublish();
            }}
            loading={isSubmitting && pressed === 'publish'}
            disabled={isSubmitting || suspended || status === 'OPERATOR_HIDDEN'}
          >
            공개하기
          </Button>
        )}
      </SaveBar>
    </>
  );
}

function Banner({ action, children }: { action?: React.ReactNode; children: React.ReactNode }) {
  return (
    <div
      role="status"
      className="flex items-start gap-3 rounded-admin-card bg-badge-yellow px-4 py-3 text-badge-yellow-text"
    >
      <TriangleAlert aria-hidden className="size-5 shrink-0" />
      <div className="min-w-0 flex-1">{children}</div>
      {action}
    </div>
  );
}

function CategoryField({ categories, current }: { categories: Category[]; current: ProgramDetail['category'] }) {
  const value = useWatch<Values, 'categoryId'>({ name: 'categoryId' });
  // 손님용 목록에는 숨긴 카테고리가 없음. 새로 고를 수는 없지만 이미 고른 것은 그대로 저장할 수 있음 (003 FR-001)
  const hidden = current && !categories.some(({ id }) => id === current.id) ? current : null;
  return (
    <div className="max-w-60">
      <SelectField name="categoryId" label="카테고리" required value={value}>
        <option value="">고르기</option>
        {hidden && <option value={hidden.id}>{`${hidden.name} (숨김)`}</option>}
        {categories.map(({ id, name }) => (
          <option key={id} value={id}>
            {name}
          </option>
        ))}
      </SelectField>
    </div>
  );
}

// 서버와 같이 앞뒤 공백을 빼고 글자 단위로 셈
const lengthHint = (value: string, max: number) =>
  `${[...value.trim()].length.toLocaleString('ko-KR')} / ${max.toLocaleString('ko-KR')}자`;

function TitleField() {
  const value = useWatch<Values, 'title'>({ name: 'title' });
  return <TextField name="title" label="제목" required hint={lengthHint(value, TITLE_MAX_LENGTH)} />;
}

function LongTextField({ name, max, ...props }: { name: 'intro' | 'inclusions' | 'materials'; max: number } & Omit<React.ComponentProps<typeof TextAreaField>, 'name'>) {
  const value = useWatch<Values, typeof name>({ name });
  return (
    <TextAreaField {...props} name={name} hint={lengthHint(value, max)} />
  );
}

type NumberFieldProps = { name: keyof Values; label: string; unit: string; hint: string; disabled?: boolean };

function NumberField({ unit, ...props }: NumberFieldProps) {
  return (
    <div className="max-w-[420px]">
      <TextField
        {...props}
        inputMode="numeric"
        required
        className="tabular-nums"
        action={<span className="shrink-0 self-center text-text-muted">{unit}</span>}
      />
    </div>
  );
}

function ImagesField() {
  const errorId = useId();
  const { getValues, setValue, getFieldState, formState } = useFormContext<Values>();
  const images = useWatch<Values, 'imageIds'>({ name: 'imageIds' });
  const error = getFieldState('imageIds', formState).error?.message;
  return (
    <div className="flex flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        사진<span className="ml-1 text-primary">*</span>
        <span className="ml-2 font-normal text-text-muted">{`${images.length} / ${MAX_IMAGES}`}</span>
      </p>
      <ProgramImages
        max={MAX_IMAGES}
        name="imageIds"
        errorId={error && errorId}
        value={images}
        onChange={(update) =>
          setValue('imageIds', update(getValues('imageIds')), { shouldDirty: true, shouldValidate: true })
        }
      />
      {error && <FieldError id={errorId}>{error}</FieldError>}
    </div>
  );
}

function AddressFields({ locked }: { locked?: boolean }) {
  const [searching, setSearching] = useState(false);
  const { setValue, setFocus } = useFormContext<Values>();
  return (
    <>
      <TextField
        name="roadAddress"
        label="주소"
        required
        readOnly
        placeholder="주소를 검색해 골라 주세요"
        disabled={locked}
        hint={locked ? '진행 중인 예약이 있어 장소를 바꿀 수 없어요.' : undefined}
        action={
          <Button disabled={locked} onClick={() => setSearching(true)}>
            주소 검색
          </Button>
        }
      />
      <TextField
        name="detailAddress"
        label="상세 주소"
        disabled={locked}
        hint={locked ? undefined : '층과 호수를 적어 주세요. 예: 2층 201호'}
      />
      <AddressDialog
        open={searching}
        onClose={() => setSearching(false)}
        onSelect={(roadAddress) => {
          setValue('roadAddress', roadAddress, { shouldDirty: true, shouldValidate: true });
          setSearching(false);
          // 창이 닫히며 초점을 "주소 검색"으로 돌려준 뒤에 옮김
          requestAnimationFrame(() => setFocus('detailAddress'));
        }}
      />
    </>
  );
}
