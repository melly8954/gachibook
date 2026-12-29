'use client';

import { IMAGE_RULES } from '@gachibook/shared';
import { LoaderCircle, Plus } from 'lucide-react';
import { useId } from 'react';

import { PhotoOrder } from './PhotoOrder';
import { RejectedImages } from './RejectedImages';
import { useImageUpload, type ImagePurpose, type UploadedImage } from './useImageUpload';

type ImagePickerProps = {
  label: string;
  purpose: ImagePurpose;
  /** 올릴 수 있는 장수 */
  max: number;
  value: UploadedImage[];
  /** 양식에서 쓸 때의 칸 이름. 이 칸에 오류가 있으면 초점이 온다 */
  name?: string;
  /** 칸 아래에 보인 오류의 id */
  errorId?: string;
  /** 한 장 올라갈 때마다 이전 값에 더하는 함수를 넘긴다. `useState`의 set 함수를 그대로 쓸 수 있다 */
  onChange: (update: (images: UploadedImage[]) => UploadedImage[]) => void;
};

/**
 * 작은 칸에서 사진 고르기와 올리기 (001 FR-021). 호스트 센터와 관리자 콘솔에서만 쓴다
 *
 * 여러 장을 받으면 첫 번째가 대표 사진이다.
 */
export function ImagePicker({ label, purpose, max, value, name, errorId, onChange }: ImagePickerProps) {
  const { uploading, rejected, pick } = useImageUpload({
    purpose,
    max,
    room: max - value.length,
    onUploaded: (image) => onChange((images) => [...images, image]),
  });
  const rejectedId = useId();
  const isMany = max > 1;

  return (
    <div role="group" aria-label={label}>
      <PhotoOrder
        images={value}
        sortable={isMany}
        showLead={isMany}
        onChange={onChange}
        onRemove={({ imageId }) => onChange((images) => images.filter((image) => image.imageId !== imageId))}
        className="flex flex-wrap gap-2"
        photoClass="size-24"
      >
        {(value.length < max || uploading) && (
          <li>
            <label
              className={`flex size-24 flex-col items-center justify-center gap-1 rounded-admin-control border border-dashed border-input-border text-text-muted has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary ${uploading ? '' : 'cursor-pointer'}`}
            >
              {uploading ? (
                <LoaderCircle aria-hidden className="size-5 animate-spin" />
              ) : (
                <Plus aria-hidden className="size-5" />
              )}
              <span aria-hidden>{`${value.length} / ${max}`}</span>
              <input
                type="file"
                aria-label="사진 추가"
                name={name}
                aria-invalid={errorId ? true : undefined}
                aria-describedby={errorId ? `${errorId} ${rejectedId}` : rejectedId}
                accept={IMAGE_RULES.types.join(',')}
                multiple={isMany}
                disabled={uploading}
                className="sr-only"
                onChange={(event) => {
                  const files = [...(event.target.files ?? [])];
                  // 같은 파일을 다시 골라도 change가 일어나게 함
                  event.target.value = '';
                  pick(files);
                }}
              />
            </label>
          </li>
        )}
      </PhotoOrder>
      <RejectedImages id={rejectedId} messages={rejected} />
    </div>
  );
}
