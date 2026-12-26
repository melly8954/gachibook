'use client';

import type { components } from '@gachibook/api-types';
import { ApiClientError, IMAGE_RULES } from '@gachibook/shared';
import { LoaderCircle, Plus, X } from 'lucide-react';
import { useId, useRef, useState } from 'react';

import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';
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
  /** 양식에서 쓸 때의 칸 이름. 이 칸에 오류가 있으면 초점이 온다 */
  name?: string;
  /** 칸 아래에 보인 오류의 id */
  errorId?: string;
  /** 한 장 올라갈 때마다 이전 값에 더하는 함수를 넘긴다. `useState`의 set 함수를 그대로 쓸 수 있다 */
  onChange: (update: (images: UploadedImage[]) => UploadedImage[]) => void;
};

/**
 * 사진 고르기와 올리기 (001 FR-021). 호스트 센터와 관리자 콘솔에서만 쓴다
 *
 * 여러 장을 골라도 한 장씩 보내, 조건을 어긴 파일만 이유와 함께 거절한다. 여러 장을 받으면 첫 번째가 대표 사진이고,
 * 끌거나 화살표 키로 순서를 바꾼다 (006 FR-001).
 */
export function ImagePicker({ label, purpose, max, value, name, errorId, onChange }: ImagePickerProps) {
  const { area, copy } = useArea();
  const redirectIfLoggedOut = useLoginRedirect();
  const [rejected, setRejected] = useState<string[]>([]);
  const [uploading, setUploading] = useState(false);
  const rejectedId = useId();
  const helpId = useId();
  const list = useRef<HTMLUListElement>(null);
  const dragging = useRef<number | null>(null);
  const [announcement, setAnnouncement] = useState('');
  const sortable = max > 1;

  const moveTo = (imageId: number, index: number) => {
    const from = value.findIndex((image) => image.imageId === imageId);
    if (from < 0 || index < 0 || index >= value.length || from === index) {
      return;
    }
    onChange((images) => {
      const moved = images.find((image) => image.imageId === imageId);
      const others = images.filter((image) => image !== moved);
      return moved ? [...others.slice(0, index), moved, ...others.slice(index)] : images;
    });
    setAnnouncement(`${value.length}장 중 ${index + 1}번째`);
  };

  const onKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>, imageId: number, index: number) => {
    const step = { ArrowLeft: -1, ArrowRight: 1 }[event.key];
    if (!step) {
      return;
    }
    event.preventDefault();
    moveTo(imageId, index + step);
    // 자리를 옮긴 버튼은 화면에 다시 놓이며 초점을 잃을 수 있음
    const handle = event.currentTarget;
    requestAnimationFrame(() => handle.focus());
  };

  const onPointerMove = ({ clientX, clientY }: React.PointerEvent) => {
    if (dragging.current === null) {
      return;
    }
    const rects = [...(list.current?.children ?? [])].slice(0, value.length).map((item) => item.getBoundingClientRect());
    moveTo(
      dragging.current,
      rects.findIndex(
        ({ left, right, top, bottom }) => clientX >= left && clientX < right && clientY >= top && clientY < bottom,
      ),
    );
  };
  const stopDragging = () => {
    dragging.current = null;
  };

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
      {/* 끄는 사진은 자리를 옮기며 화면에 다시 놓이므로, 끝까지 움직이지 않는 목록이 포인터를 받음 */}
      <ul
        ref={list}
        onPointerMove={onPointerMove}
        onPointerUp={stopDragging}
        onPointerCancel={stopDragging}
        className="flex flex-wrap gap-2"
      >
        {value.map(({ imageId, url }, index) => (
          <li key={imageId} className="relative">
            <Photo src={url} alt="올린 사진" className="size-24 rounded-admin-control" />
            {sortable && (
              <button
                type="button"
                aria-label={`${index + 1}번째 사진 순서 바꾸기`}
                aria-describedby={helpId}
                onKeyDown={(event) => onKeyDown(event, imageId, index)}
                onPointerDown={(event) => {
                  if (event.button === 0) {
                    list.current?.setPointerCapture(event.pointerId);
                    dragging.current = imageId;
                  }
                }}
                className="absolute inset-0 cursor-grab! touch-none rounded-admin-control active:cursor-grabbing!"
              />
            )}
            {sortable && index === 0 && (
              <span className="pointer-events-none absolute top-1 left-1">
                <StatusBadge tone="green" label="대표" />
              </span>
            )}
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
                name={name}
                aria-invalid={errorId ? true : undefined}
                aria-describedby={errorId ? `${errorId} ${rejectedId}` : rejectedId}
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
      {sortable && (
        <>
          <p id={helpId} hidden>
            끌어서 옮기거나 왼쪽과 오른쪽 화살표 키로 옮겨요.
          </p>
          <p aria-live="polite" className="sr-only">
            {announcement}
          </p>
        </>
      )}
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
