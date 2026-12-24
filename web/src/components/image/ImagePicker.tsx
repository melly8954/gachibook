'use client';

import type { components } from '@gachibook/api-types';
import { ApiClientError, IMAGE_RULES } from '@gachibook/shared';
import { LoaderCircle, Plus, X } from 'lucide-react';
import { useId, useState } from 'react';

import { Photo } from '@/components/display/Photo';
import { apiFetch } from '@/lib/api/client';
import { useLoginRedirect } from '@/lib/api/ApiProvider';
import { useArea } from '@/lib/area/AreaProvider';
import { checkImage } from '@/lib/image/checkImage';

export type UploadedImage = components['schemas']['UploadedImage'];
type Purpose = components['schemas']['ImageUploadForm']['purpose'];

type ImagePickerProps = {
  label: string;
  /** 호스트 센터는 PROFILE·PROGRAM, 관리자 콘솔은 BANNER·NOTICE (001 api-common 5장) */
  purpose: Purpose;
  /** 올릴 수 있는 장수 */
  max: number;
  value: UploadedImage[];
  /** 한 장 올라갈 때마다 이전 값에 더하는 함수를 넘긴다. `useState`의 set 함수를 그대로 쓸 수 있다 */
  onChange: (update: (images: UploadedImage[]) => UploadedImage[]) => void;
};

/**
 * 사진 고르기와 올리기 (001 FR-021). 호스트 센터와 관리자 콘솔에서만 쓴다
 *
 * 여러 장을 골라도 한 장씩 보내, 조건을 어긴 파일만 이유와 함께 거절한다.
 */
export function ImagePicker({ label, purpose, max, value, onChange }: ImagePickerProps) {
  const { area, copy } = useArea();
  const redirectIfLoggedOut = useLoginRedirect();
  const [rejected, setRejected] = useState<string[]>([]);
  const [uploading, setUploading] = useState(false);
  const rejectedId = useId();

  const reasonOf = (error: unknown): string => {
    if (error instanceof ApiClientError) {
      if (error.code === 'IMAGE_INVALID_TYPE') {
        return copy.imageType;
      }
      if (error.code === 'IMAGE_TOO_LARGE_DIMENSION') {
        return copy.imageSide;
      }
      if (error.status === 413) {
        return copy.imageBytes;
      }
    }
    return copy.imageFailed;
  };

  /** 올리지 못하면 그 이유를 돌려준다 */
  const upload = async (file: File): Promise<string | null> => {
    const problem = await checkImage(file);
    if (problem) {
      return { type: copy.imageType, bytes: copy.imageBytes, side: copy.imageSide }[problem];
    }
    const body = new FormData();
    body.append('file', file);
    body.append('purpose', purpose);
    try {
      const image = await apiFetch<UploadedImage>(`/api/${area}/images`, { method: 'POST', body });
      onChange((images) => [...images, image]);
      return null;
    } catch (error) {
      redirectIfLoggedOut(error);
      return reasonOf(error);
    }
  };

  const pick = async (files: File[]) => {
    setUploading(true);
    setRejected([]);
    let count = value.length;
    for (const file of files) {
      const reason = count < max ? await upload(file) : copy.imageCount(max);
      if (reason) {
        setRejected((messages) => [...messages, `${file.name}: ${reason}`]);
      } else {
        count += 1;
      }
    }
    setUploading(false);
  };

  return (
    <div role="group" aria-label={label}>
      <ul className="flex flex-wrap gap-2">
        {value.map(({ imageId, url }) => (
          <li key={imageId} className="relative">
            <Photo src={url} alt="올린 사진" className="size-24 rounded-admin-control" />
            <button
              type="button"
              aria-label="사진 빼기"
              onClick={() => onChange((images) => images.filter((image) => image.imageId !== imageId))}
              className="absolute top-1 right-1 rounded-pill bg-card p-1 text-text shadow-floating"
            >
              <X aria-hidden className="size-4" />
            </button>
          </li>
        ))}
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
                aria-describedby={rejectedId}
                accept={IMAGE_RULES.types.join(',')}
                multiple={max > 1}
                disabled={uploading}
                className="sr-only"
                onChange={(event) => {
                  const files = [...(event.target.files ?? [])];
                  // 같은 파일을 다시 골라도 change가 일어나게 함
                  event.target.value = '';
                  void pick(files);
                }}
              />
            </label>
          </li>
        )}
      </ul>
      {rejected.length > 0 && (
        <div id={rejectedId} role="alert" className="mt-2 text-admin-caption text-error">
          <p className="font-bold">{copy.imageRejected}</p>
          <ul>
            {rejected.map((message, index) => (
              <li key={index}>{message}</li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
