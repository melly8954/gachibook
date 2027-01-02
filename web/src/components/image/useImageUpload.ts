import type { components } from '@gachibook/api-types';
import { ApiClientError } from '@gachibook/shared';
import { useState } from 'react';

import { apiFetch } from '@/lib/api/client';
import { useLoginRedirect } from '@/lib/api/ApiProvider';
import { useArea } from '@/lib/area/AreaProvider';
import { checkImage } from '@/lib/image/checkImage';

export type UploadedImage = components['schemas']['UploadedImage'];
export type ImagePurpose = components['schemas']['ImageUploadForm']['purpose'];

type UploadOptions = {
  /** 호스트 센터는 PROFILE·PROGRAM, 관리자 콘솔은 BANNER·NOTICE (001 api-common 5장) */
  purpose: ImagePurpose;
  /** 올릴 수 있는 장수 */
  max: number;
  /** 지금 더 올릴 수 있는 장수 */
  room: number;
  /** 한 장 올라갈 때마다 부른다 */
  onUploaded: (image: UploadedImage) => void | Promise<unknown>;
};

/** 사진 올리기 (001 FR-021). 여러 장을 골라도 한 장씩 보내, 조건을 어긴 파일만 이유와 함께 거절한다 */
export function useImageUpload({ purpose, max, room, onUploaded }: UploadOptions) {
  const { area, copy } = useArea();
  const redirectIfLoggedOut = useLoginRedirect();
  const [rejected, setRejected] = useState<string[]>([]);
  const [uploading, setUploading] = useState(false);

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
    let image: UploadedImage;
    try {
      image = await apiFetch<UploadedImage>(`/api/${area}/images`, { method: 'POST', body });
    } catch (error) {
      redirectIfLoggedOut(error);
      return reasonOf(error);
    }
    await onUploaded(image);
    return null;
  };

  const pick = async (files: File[]) => {
    setUploading(true);
    setRejected([]);
    let count = 0;
    for (const file of files) {
      const reason = count < room ? await upload(file) : copy.imageCount(max);
      if (reason) {
        setRejected((messages) => [...messages, `${file.name}: ${reason}`]);
      } else {
        count += 1;
      }
    }
    setUploading(false);
  };

  return { uploading, rejected, pick: (files: File[]) => void pick(files) };
}
