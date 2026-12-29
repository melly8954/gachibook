'use client';

import { X } from 'lucide-react';
import { useId, useRef, useState } from 'react';

import { Photo } from '@/components/display/Photo';
import { StatusBadge } from '@/components/display/StatusBadge';

import type { UploadedImage } from './useImageUpload';

type PhotoOrderProps = {
  images: UploadedImage[];
  /** 순서를 바꾸거나 뺄 수 있는지 여부 */
  disabled?: boolean;
  sortable?: boolean;
  /** 첫 번째 사진에 "대표"를 보일지 여부 */
  showLead?: boolean;
  /** 사진마다 몇 번째인지 보일지 여부. 첫 번째는 "대표"가 먼저다 */
  showNumber?: boolean;
  /** 사진마다 "끌어서 순서 바꾸기"를 적을지 여부 */
  showHint?: boolean;
  /** 끄는 동안 자리가 바뀔 때마다 이전 값을 바꾸는 함수를 넘긴다 */
  onChange: (update: (images: UploadedImage[]) => UploadedImage[]) => void;
  /** 끌기를 마치거나 화살표 키로 옮긴 뒤에 부른다 */
  onMoved?: () => void;
  onRemove: (image: UploadedImage) => void;
  /** 누른 사진을 고르는 목록 */
  selectedId?: number;
  onSelect?: (imageId: number) => void;
  /** 목록의 배치 */
  className: string;
  /** 사진의 크기 */
  photoClass: string;
  /** 사진 다음에 둘 칸 */
  children?: React.ReactNode;
};

/** 올린 사진의 목록. 끌거나 화살표 키로 순서를 바꾼다 (005 FR-005, 006 FR-001) */
export function PhotoOrder({
  images,
  disabled = false,
  sortable = true,
  showLead = false,
  showNumber = false,
  showHint = false,
  onChange,
  onMoved,
  onRemove,
  selectedId,
  onSelect,
  className,
  photoClass,
  children,
}: PhotoOrderProps) {
  const helpId = useId();
  const list = useRef<HTMLUListElement>(null);
  const dragging = useRef<number | null>(null);
  const [announcement, setAnnouncement] = useState('');

  const moveTo = (imageId: number, index: number): boolean => {
    const from = images.findIndex((image) => image.imageId === imageId);
    if (from < 0 || index < 0 || index >= images.length || from === index) {
      return false;
    }
    onChange((current) => {
      const moved = current.find((image) => image.imageId === imageId);
      const others = current.filter((image) => image !== moved);
      return moved ? [...others.slice(0, index), moved, ...others.slice(index)] : current;
    });
    setAnnouncement(`${images.length}장 중 ${index + 1}번째`);
    return true;
  };

  const onKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>, imageId: number, index: number) => {
    const step = { ArrowLeft: -1, ArrowRight: 1 }[event.key];
    if (!step) {
      return;
    }
    event.preventDefault();
    if (moveTo(imageId, index + step)) {
      onMoved?.();
    }
    // 자리를 옮긴 버튼은 화면에 다시 놓이며 초점을 잃을 수 있음
    const handle = event.currentTarget;
    requestAnimationFrame(() => handle.focus());
  };

  const onPointerMove = ({ clientX, clientY }: React.PointerEvent) => {
    if (dragging.current === null) {
      return;
    }
    const rects = [...(list.current?.children ?? [])]
      .slice(0, images.length)
      .map((item) => item.getBoundingClientRect());
    moveTo(
      dragging.current,
      rects.findIndex(
        ({ left, right, top, bottom }) => clientX >= left && clientX < right && clientY >= top && clientY < bottom,
      ),
    );
  };
  const stopDragging = () => {
    if (dragging.current !== null) {
      dragging.current = null;
      onMoved?.();
    }
  };

  return (
    <>
      {/* 끄는 사진은 자리를 옮기며 화면에 다시 놓이므로, 끝까지 움직이지 않는 목록이 포인터를 받음 */}
      <ul
        ref={list}
        onPointerMove={onPointerMove}
        onPointerUp={stopDragging}
        onPointerCancel={stopDragging}
        className={className}
      >
        {images.map((image, index) => (
          <li key={image.imageId} className="relative">
            <Photo
              src={image.url}
              alt="올린 사진"
              className={`rounded-admin-control ${photoClass} ${selectedId === image.imageId ? 'outline-2 outline-offset-1 outline-primary-fill' : ''}`}
            />
            {sortable && (
              <button
                type="button"
                disabled={disabled}
                aria-label={`${index + 1}번째 사진 순서 바꾸기`}
                aria-describedby={helpId}
                aria-current={selectedId === image.imageId ? 'true' : undefined}
                onKeyDown={(event) => onKeyDown(event, image.imageId, index)}
                onClick={() => onSelect?.(image.imageId)}
                onPointerDown={(event) => {
                  if (event.button === 0) {
                    list.current?.setPointerCapture(event.pointerId);
                    dragging.current = image.imageId;
                    // 포인터를 목록이 받으면 click이 버튼에 오지 않음
                    onSelect?.(image.imageId);
                  }
                }}
                className="absolute inset-0 cursor-grab! touch-none rounded-admin-control active:cursor-grabbing!"
              />
            )}
            {showLead && index === 0 && (
              <span className="pointer-events-none absolute top-1 left-1">
                <StatusBadge tone="green" label="대표" />
              </span>
            )}
            {showNumber && !(showLead && index === 0) && (
              <span
                aria-hidden
                className="pointer-events-none absolute top-1 left-1 flex size-6 items-center justify-center rounded-pill bg-card text-label text-text shadow-floating"
              >
                {index + 1}
              </span>
            )}
            {showHint && (
              <span className="pointer-events-none absolute bottom-1.5 left-1.5 rounded-pill bg-card px-2 py-0.5 text-admin-caption text-text shadow-floating">
                끌어서 순서 바꾸기
              </span>
            )}
            <button
              type="button"
              disabled={disabled}
              aria-label="사진 빼기"
              onClick={() => onRemove(image)}
              className="absolute top-1 right-1 rounded-pill bg-card p-1 text-text shadow-floating"
            >
              <X aria-hidden className="size-4" />
            </button>
          </li>
        ))}
        {children}
      </ul>
      {sortable && (
        <>
          <p id={helpId} hidden>
            {onSelect && '누르면 크게 보여요. '}끌어서 옮기거나 왼쪽과 오른쪽 화살표 키로 옮겨요.
          </p>
          <p aria-live="polite" className="sr-only">
            {announcement}
          </p>
        </>
      )}
    </>
  );
}
