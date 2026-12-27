'use client';

import type { components } from '@gachibook/api-types';
import { useFormContext, useWatch } from 'react-hook-form';
import { z } from 'zod';

import { useToast } from '@/components/feedback/Toast';
import { AppForm } from '@/components/form/AppForm';
import { SaveBar } from '@/components/form/SaveBar';
import { SubmitButton } from '@/components/form/SubmitButton';
import { HostInfoFields } from '@/components/host/HostInfoFields';
import { ImagePicker, type UploadedImage } from '@/components/image/ImagePicker';
import { checkBusiness, hostInfoShape, toHostInfoForm, toHostInfoValues } from '@/lib/host/schema';

import type { HostProfile } from './page';

const schema = z
  .object({
    ...hostInfoShape,
    images: z.array(z.custom<UploadedImage>()),
    // 화면이 새로 읽은 version이 고치던 옛 값에 붙지 않게 양식의 값으로 함께 듦 (001 FR-022)
    version: z.number(),
  })
  .superRefine(checkBusiness);
type Values = z.infer<typeof schema>;

const toValues = (profile: HostProfile): Values => ({
  ...toHostInfoValues(profile),
  images: profile.profileImage ? [profile.profileImage] : [],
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
      className="flex max-w-[560px] flex-col gap-5"
      onSubmit={async (values) => {
        const saved = await onSave({
          ...toHostInfoForm(values),
          profileImageId: values.images[0]?.imageId ?? null,
          version: values.version,
        });
        toast.success('프로필을 저장했어요.');
        return toValues(saved);
      }}
      onReload={async () => toValues(await onReload())}
    >
      <ProfileImageField />
      <HostInfoFields />
      <SaveBar>
        <SubmitButton>저장</SubmitButton>
      </SaveBar>
    </AppForm>
  );
}

function ProfileImageField() {
  const { getValues, setValue } = useFormContext<Values>();
  const images = useWatch<Values, 'images'>({ name: 'images' });
  return (
    <div className="flex flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        프로필 사진
      </p>
      <ImagePicker
        label="프로필 사진"
        purpose="PROFILE"
        max={1}
        value={images}
        onChange={(update) => setValue('images', update(getValues('images')), { shouldDirty: true })}
      />
      <p className="text-admin-caption text-text-muted">소개와 함께 손님에게 보여요.</p>
    </div>
  );
}
