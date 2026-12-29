'use client';

import { UserRound } from 'lucide-react';

import { Photo } from '@/components/display/Photo';
import { ImageDrop, ImageGuide } from '@/components/image/ImageDrop';
import { Button } from '@/components/ui/Button';

import { useImageSave } from './useImageSave';
import type { ProfileSaver } from './useProfileSave';

/** 프로필 사진. 올리거나 빼는 즉시 저장한다 (005 H-09) */
export function ProfilePhoto({ saver }: { saver: ProfileSaver }) {
  const { saving, saveImages } = useImageSave(saver);
  const image = saver.profile.profileImage;
  return (
    <div role="group" aria-label="프로필 사진" className="flex flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        프로필 사진
      </p>
      <div className="grid grid-cols-[150px_minmax(0,1fr)] items-center gap-5">
        <div className="flex flex-col items-center gap-1">
          {image ? (
            <>
              <Photo src={image.url} alt="프로필 사진" icon={UserRound} className="size-28 rounded-pill" />
              <Button
                variant="text"
                disabled={saving}
                onClick={() => void saveImages({ profileImageId: null }, '프로필 사진을 뺐어요.')}
              >
                사진 빼기
              </Button>
            </>
          ) : (
            <>
              <span className="flex size-28 items-center justify-center rounded-pill bg-surface text-text-disabled">
                <UserRound aria-hidden className="size-10" />
              </span>
              <p className="text-admin-caption text-text-muted">사진 없음</p>
            </>
          )}
        </div>
        <ImageDrop
          label="프로필 사진 올리기"
          purpose="PROFILE"
          max={1}
          // 올리면 지금 사진을 대신함
          room={1}
          disabled={saving}
          onUploaded={({ imageId }) => saveImages({ profileImageId: imageId }, '프로필 사진을 저장했어요.')}
        />
      </div>
      <ImageGuide
        items={[
          '동그랗게 잘려 보여요. 얼굴이나 공방 이름이 가운데 오게 해 주세요.',
          '직접 찍었거나 써도 되는 사진만 올려 주세요.',
        ]}
      />
    </div>
  );
}
