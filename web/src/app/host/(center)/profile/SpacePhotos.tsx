'use client';

import { useRef, useState } from 'react';

import { ImageDrop, ImageGuide } from '@/components/image/ImageDrop';
import { PhotoOrder } from '@/components/image/PhotoOrder';
import type { UploadedImage } from '@/components/image/useImageUpload';

import { useImageSave } from './useImageSave';
import { imageIds, type ProfileSaver } from './useProfileSave';

const MAX_IMAGES = 3;

/** 공간 사진. 올리거나 빼거나 순서를 바꾸는 즉시 저장한다 (005 H-09) */
export function SpacePhotos({ saver }: { saver: ProfileSaver }) {
  const { saveImages } = useImageSave(saver);
  const [images, setImages] = useState(saver.profile.spaceImages);
  // 끌기와 여러 장 올리기는 다시 그리기 전에 이어지므로 가장 최근 목록을 따로 듦
  const latest = useRef(images);
  const sent = useRef(String(imageIds(images)));

  const show = (next: UploadedImage[]) => {
    latest.current = next;
    setImages(next);
  };
  const save = async (done: string) => {
    const ids = imageIds(latest.current);
    if (sent.current === String(ids)) {
      return;
    }
    sent.current = String(ids);
    if (!(await saveImages({ spaceImageIds: ids }, done))) {
      const { spaceImages } = saver.current();
      sent.current = String(imageIds(spaceImages));
      show(spaceImages);
    }
  };

  return (
    <div role="group" aria-label="공간 사진" className="flex flex-col gap-1.5">
      <p aria-hidden className="font-bold">
        공간 사진<span className="ml-2 font-normal text-text-muted">{`${images.length} / ${MAX_IMAGES}`}</span>
      </p>
      <PhotoOrder
        images={images}
        sortable={images.length > 1}
        showNumber
        showHint={images.length > 1}
        onChange={(update) => show(update(latest.current))}
        onMoved={() => void save('공간 사진의 순서를 바꿨어요.')}
        onRemove={({ imageId }) => {
          show(latest.current.filter((image) => image.imageId !== imageId));
          void save('공간 사진을 뺐어요.');
        }}
        className="mb-1.5 grid grid-cols-3 gap-3"
        photoClass="aspect-[4/3] w-full"
      >
        {Array.from({ length: MAX_IMAGES - images.length }, (_, index) => (
          <li
            key={`empty-${index}`}
            aria-hidden
            className="flex aspect-[4/3] items-center justify-center rounded-admin-control bg-surface text-text-disabled"
          >
            {images.length + index + 1}
          </li>
        ))}
      </PhotoOrder>
      <ImageDrop
        label="공간 사진 추가"
        purpose="PROFILE"
        max={MAX_IMAGES}
        room={MAX_IMAGES - images.length}
        onUploaded={(image) => {
          show([...latest.current, image]);
          return save('공간 사진을 저장했어요.');
        }}
      />
      <ImageGuide
        items={[
          '3장까지 넣을 수 있고, 사진을 끌어 순서를 바꿔요. 이 순서대로 손님에게 보여요.',
          '다른 사람의 얼굴이 나오면 먼저 동의를 받아 주세요.',
        ]}
      />
    </div>
  );
}
