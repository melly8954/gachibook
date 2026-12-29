'use client';

import type { components } from '@gachibook/api-types';
import { useFormContext, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { HostInfoFields } from '@/components/host/HostInfoFields';
import { HostIntro } from '@/components/host/HostIntro';
import { ImagePicker, type UploadedImage } from '@/components/image/ImagePicker';
import { checkBusiness, hostInfoShape, toHostInfoForm, toHostInfoValues } from '@/lib/host/schema';

import type { HostProfile } from './page';

const schema = z
  .object({
    ...hostInfoShape,
    images: z.array(z.custom<UploadedImage>()),
    spaceImages: z.array(z.custom<UploadedImage>()),
    // 화면이 새로 읽은 version이 고치던 옛 값에 붙지 않게 양식의 값으로 함께 듦 (001 FR-022)
    version: z.number(),
  })
  .superRefine(checkBusiness);
type Values = z.infer<typeof schema>;

const toValues = (profile: HostProfile): Values => ({
  ...toHostInfoValues(profile),
  images: profile.profileImage ? [profile.profileImage] : [],
  spaceImages: profile.spaceImages,
  version: profile.version,
});

type ProfileFormProps = {
  profile: HostProfile;
  onSave: (form: components['schemas']['HostProfileForm']) => Promise<HostProfile>;
  onReload: () => Promise<HostProfile>;
};

/** 저장하면 바로 반영되는 프로필 (005 FR-005) */
export function ProfileForm({ profile, onSave, onReload }: ProfileFormProps) {
  const toast = useToast();
  return (
    <AppForm
      schema={schema}
      defaultValues={toValues(profile)}
      className="grid grid-cols-[minmax(0,560px)_minmax(0,400px)] gap-8"
      onSubmit={async (values) => {
        const saved = await onSave({
          ...toHostInfoForm(values),
          profileImageId: values.images[0]?.imageId ?? null,
          spaceImageIds: values.spaceImages.map(({ imageId }) => imageId),
          version: values.version,
        });
        toast.success('프로필을 저장했어요.');
        return toValues(saved);
      }}
      onReload={async () => toValues(await onReload())}
    >
      <div className="flex flex-col gap-5">
        <ImagesField name="images" label="프로필 사진" max={1} help="소개와 함께 손님에게 보여요." />
        <HostInfoFields />
        <ImagesField
          name="spaceImages"
          label="공간 사진"
          max={3}
          help="공방처럼 프로그램을 여는 공간을 보여 주세요. 3장까지 넣고 순서를 바꿀 수 있어요."
        />
      </div>
      <GuestPreview activityName={profile.activityName} />
      <SaveBar>
        <SubmitButton>저장</SubmitButton>
      </SaveBar>
    </AppForm>
  );
}

/** 저장하기 전의 입력으로 그리는, 프로그램 상세의 호스트 영역 */
function GuestPreview({ activityName }: { activityName: string }) {
  const images = useWatch<Values, 'images'>({ name: 'images' });
  const spaceImages = useWatch<Values, 'spaceImages'>({ name: 'spaceImages' });
  const intro = useWatch<Values, 'intro'>({ name: 'intro' });
  return (
    <aside aria-label="손님에게 보이는 모습" className="sticky top-19 flex flex-col gap-1.5 self-start">
      <p aria-hidden className="font-bold">
        손님에게 보이는 모습
      </p>
      <div className="flex flex-col gap-3 rounded-card border border-divider bg-background p-5 text-body">
        <p className="text-title">호스트</p>
        <HostIntro
          activityName={activityName}
          profileImageUrl={images[0]?.url ?? null}
          spaceImageUrls={spaceImages.map(({ url }) => url)}
          intro={intro.trim() || '소개를 입력하면 여기에 보여요.'}
        />
      </div>
      <p className="text-admin-caption text-text-muted">프로그램 상세에 이렇게 보여요. 저장해야 손님에게 반영돼요.</p>
    </aside>
  );
}

type ImagesFieldProps = { name: 'images' | 'spaceImages'; label: string; max: number; help: string };

function ImagesField({ name, label, max, help }: ImagesFieldProps) {
  const { getValues, setValue } = useFormContext<Values>();
  const images = useWatch<Values, typeof name>({ name });
  return (
    <div className="flex flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        {label}
      </p>
      <ImagePicker
        label={label}
        purpose="PROFILE"
        max={max}
        value={images}
        onChange={(update) => setValue(name, update(getValues(name)), { shouldDirty: true })}
      />
      <p className="text-admin-caption text-text-muted">{help}</p>
    </div>
  );
}
