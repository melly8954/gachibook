'use client';

import { ChevronLeft, ChevronRight, Image as ImageIcon } from 'lucide-react';
import { useState } from 'react';

import { Photo } from '@/components/display/Photo';
import { ImageDrop, ImageGuide } from '@/components/image/ImageDrop';
import { PhotoOrder } from '@/components/image/PhotoOrder';
import type { UploadedImage } from '@/components/image/useImageUpload';

import { TurnButton } from './ProgramPhotos';

type ProgramImagesProps = {
  max: number;
  value: UploadedImage[];
  /** 양식에서 쓸 때의 칸 이름. 이 칸에 오류가 있으면 초점이 온다 */
  name: string;
  errorId?: string;
  onChange: (update: (images: UploadedImage[]) => UploadedImage[]) => void;
};

/** 프로그램 사진 올리기. 손님 화면처럼 넘겨 보고, 작은 사진으로 순서를 바꾼다 (006 H-04) */
export function ProgramImages({ max, value, name, errorId, onChange }: ProgramImagesProps) {
  const [selectedId, setSelectedId] = useState<number>();
  // 순서를 바꿔도 고른 사진을 따라감. 고른 적이 없으면 대표 사진
  const index = Math.max(
    0,
    value.findIndex(({ imageId }) => imageId === selectedId),
  );
  const shown = value.at(index);
  const isMany = value.length > 1;

  const remove = ({ imageId }: UploadedImage) => {
    if (imageId === shown?.imageId) {
      setSelectedId((value[index + 1] ?? value[index - 1])?.imageId);
    }
    onChange((images) => images.filter((image) => image.imageId !== imageId));
  };

  return (
    <div role="group" aria-label="사진" className="flex flex-col gap-3">
      <div className="grid grid-cols-[minmax(0,360px)_minmax(0,1fr)] gap-5">
        <div className="relative aspect-square">
          {shown ? (
            <Photo src={shown.url} alt={`큰 사진 ${index + 1}`} className="size-full rounded-card" />
          ) : (
            <div className="flex size-full flex-col items-center justify-center gap-2 rounded-card bg-surface px-4 text-center text-text-muted">
              <ImageIcon aria-hidden className="size-8" />
              <p className="text-admin-caption">올린 사진이 손님 화면처럼 여기에 보여요.</p>
            </div>
          )}
          {isMany && (
            <>
              <TurnButton
                label="이전 사진"
                icon={ChevronLeft}
                side="left-3"
                disabled={index === 0}
                onClick={() => setSelectedId(value[index - 1].imageId)}
              />
              <TurnButton
                label="다음 사진"
                icon={ChevronRight}
                side="right-3"
                disabled={index === value.length - 1}
                onClick={() => setSelectedId(value[index + 1].imageId)}
              />
              <p
                aria-live="polite"
                className="absolute right-3 bottom-3 rounded-pill bg-card px-3 py-1 text-label text-text shadow-floating"
              >
                {`${index + 1} / ${value.length}`}
              </p>
            </>
          )}
        </div>
        <div className="flex flex-col gap-3">
          <ImageDrop
            label="사진 추가"
            purpose="PROGRAM"
            max={max}
            room={max - value.length}
            name={name}
            errorId={errorId}
            onUploaded={(image) => onChange((images) => [...images, image])}
          />
          <ImageGuide
            items={[`${max}장까지 넣을 수 있어요. 맨 앞 사진이 대표 사진이에요.`, '직접 찍었거나 써도 되는 사진만 올려 주세요.']}
          />
        </div>
      </div>
      {value.length > 0 && (
        <PhotoOrder
          images={value}
          sortable={isMany}
          showLead
          showNumber
          selectedId={isMany ? shown?.imageId : undefined}
          onSelect={setSelectedId}
          onChange={onChange}
          onRemove={remove}
          className="grid grid-cols-6 gap-3"
          photoClass="aspect-square w-full"
        />
      )}
      {isMany && <p className="text-admin-caption text-text-muted">끌어서 순서 바꾸기</p>}
    </div>
  );
}
