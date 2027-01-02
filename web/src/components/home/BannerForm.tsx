'use client';

import type { components } from '@gachibook/api-types';
import { isBannerRatio } from '@gachibook/shared';
import { useId } from 'react';
import { useFormContext, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { Photo } from '@/components/display/Photo';
import { AppForm } from '@/components/form/AppForm';
import { FieldError, TextField } from '@/components/form/fields';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { ImagePicker } from '@/components/image/ImagePicker';
import type { UploadedImage } from '@/components/image/useImageUpload';
import { ButtonLink } from '@/components/ui/Button';

import { BANNERS_PATH, periodSchema, toPeriodRequest, toPeriodValues, type AdminBanner } from './adminHome';
import { LinkTargetField } from './LinkTargetField';
import { PeriodFields } from './PeriodFields';
import type { Target } from './TargetSearch';

type BannerRequest = components['schemas']['BannerForm'];

// 서버의 Banner와 같은 값
const ALT_TEXT_MAX_LENGTH = 100;
const LAST_ORDER = 9999;

const schema = z
  .object({
    // 서버의 칸 이름에 맞춰 오류를 그 칸에 보임. 한 장까지 담는다
    imageId: z.array(z.custom<UploadedImage>()).min(1, '이미지를 올리십시오.'),
    altText: z
      .string()
      .refine((text) => text.trim() !== '', '이미지 설명 문구를 입력하십시오.')
      // 서버처럼 이모지도 한 글자로 셈
      .refine((text) => [...text.trim()].length <= ALT_TEXT_MAX_LENGTH, `이미지 설명 문구는 ${ALT_TEXT_MAX_LENGTH}자까지 쓸 수 있습니다.`),
    linkType: z.enum(['NONE', 'PROGRAM', 'CATEGORY', 'NOTICE']),
    linkId: z.custom<Target | null>(),
    ...periodSchema,
    displayOrder: z
      .string()
      .refine((text) => /^\d+$/.test(text) && Number(text) >= 1 && Number(text) <= LAST_ORDER, `순서는 1부터 ${LAST_ORDER}까지의 숫자로 입력하십시오.`),
  })
  // 저장한 대상이 지워진 배너는 번호가 없는 대상으로 남아 그대로 저장할 수 있음 (010 research R10)
  .refine(({ linkType, linkId }) => linkType === 'NONE' || linkId !== null, {
    path: ['linkId'],
    message: '연결할 대상을 고르십시오.',
    // 다른 칸이 비어 있어도 함께 알림
    when: () => true,
  });
export type BannerValues = z.infer<typeof schema>;

export function toBannerValues(banner: AdminBanner): BannerValues {
  const { image, altText, link, displayOrder } = banner;
  const { type, ...target } = link;
  return {
    imageId: [image],
    altText,
    linkType: type,
    linkId: type === 'NONE' ? null : target,
    ...toPeriodValues(banner),
    displayOrder: String(displayOrder),
  };
}

export const newBannerValues = (displayOrder: number): BannerValues => ({
  imageId: [],
  altText: '',
  linkType: 'NONE',
  linkId: null,
  startsAt: '',
  endsAt: '',
  displayOrder: String(displayOrder),
});

type BannerFormProps = {
  defaultValues: BannerValues;
  onSave: (request: Omit<BannerRequest, 'version'>) => Promise<BannerValues | void>;
  onReload?: () => Promise<BannerValues>;
};

/** A-16 배너의 등록과 수정 양식 (010 FR-001) */
export function BannerForm({ defaultValues, onSave, onReload }: BannerFormProps) {
  return (
    <AppForm
      schema={schema}
      defaultValues={defaultValues}
      onReload={onReload}
      onSubmit={({ imageId: [image], altText, linkType, linkId, displayOrder, ...period }) =>
        onSave({
          imageId: image.imageId,
          altText,
          linkType,
          linkId: linkId?.id ?? null,
          ...toPeriodRequest(period),
          displayOrder: Number(displayOrder),
        })
      }
    >
      <div className="flex flex-col gap-5 rounded-admin-card border border-divider bg-card p-5">
        <ImageField />
        <div className="max-w-[520px]">
          <TextField
            name="altText"
            label="이미지 설명 문구"
            required
            hint="화면 읽기 프로그램이 읽는 문구입니다. 이미지에 적힌 내용을 씁니다."
          />
        </div>
        <LinkTargetField />
        <PeriodFields />
        <div className="max-w-[180px]">
          <TextField
            name="displayOrder"
            label="순서"
            inputMode="numeric"
            required
            hint="작은 수가 먼저 보입니다."
          />
        </div>
      </div>
      <SaveBar>
        <ButtonLink href={BANNERS_PATH}>취소</ButtonLink>
        <SubmitButton>저장</SubmitButton>
      </SaveBar>
    </AppForm>
  );
}

function ImageField() {
  const { getValues, setValue, getFieldState, formState } = useFormContext<BannerValues>();
  const images = useWatch<BannerValues, 'imageId'>({ name: 'imageId' });
  const errorId = useId();
  const error = getFieldState('imageId', formState).error?.message;
  const [image] = images;
  return (
    <div className="flex flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        이미지<span className="ml-1 text-primary">*</span>
      </p>
      <div className="flex items-start gap-4">
        <ImagePicker
          label="이미지"
          purpose="BANNER"
          max={1}
          name="imageId"
          errorId={error && errorId}
          value={images}
          onChange={(update) =>
            setValue('imageId', update(getValues('imageId')), { shouldDirty: true, shouldValidate: true })
          }
        />
        {image && (
          <figure className="flex flex-col gap-1">
            <Photo src={image.url} alt="손님 화면에 보일 모양" className="aspect-[2/1] w-80 rounded-card" />
            <figcaption aria-hidden className="text-admin-caption text-text-muted">
              손님 화면에 보일 모양
            </figcaption>
          </figure>
        )}
      </div>
      {error && <FieldError id={errorId}>{error}</FieldError>}
      {image && !isBannerRatio(image.width, image.height) && (
        <p role="status" className="text-admin-caption text-warning">
          가로 2:1 비율이 아닙니다. 가운데를 기준으로 잘려 보입니다.
        </p>
      )}
      <p className="text-admin-caption text-text-muted">가로 2:1 비율의 JPG, PNG, WEBP 이미지를 올립니다.</p>
    </div>
  );
}
