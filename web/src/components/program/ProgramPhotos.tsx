'use client';

import type { components } from '@gachibook/api-types';
import { ChevronLeft, ChevronRight, type LucideIcon } from 'lucide-react';
import { useRef, useState } from 'react';

import { Photo } from '@/components/display/Photo';

type ProgramPhotosProps = {
  title: string;
  /** 보일 순서. 첫 장이 대표 사진이다 */
  photos: components['schemas']['Photo'][];
  /** 사진을 불러오지 못했을 때 쓸 카테고리의 표시 순서와 아이콘 */
  categoryOrder?: number;
  icon?: LucideIcon;
};

/** C-03의 사진 넘겨 보기. 밀거나 버튼, 키보드로 넘긴다 (007 C-03) */
export function ProgramPhotos({ title, photos, categoryOrder, icon }: ProgramPhotosProps) {
  const track = useRef<HTMLDivElement>(null);
  const [index, setIndex] = useState(0);
  // 큰 사진 10장을 한꺼번에 받지 않게 본 곳의 다음 장까지만 불러옴
  const [loadedCount, setLoadedCount] = useState(2);
  const isMany = photos.length > 1;

  const show = (next: number) => {
    if (track.current && next >= 0 && next < photos.length) {
      track.current.scrollTo({ left: next * track.current.clientWidth });
    }
  };
  const onScroll = ({ currentTarget }: React.UIEvent<HTMLDivElement>) => {
    const next = Math.round(currentTarget.scrollLeft / currentTarget.clientWidth);
    setIndex(next);
    setLoadedCount((count) => Math.max(count, next + 2));
  };
  const onKeyDown = (event: React.KeyboardEvent) => {
    const step = { ArrowLeft: -1, ArrowRight: 1 }[event.key];
    if (step) {
      // 브라우저가 조금씩 스크롤하는 대신 한 장씩 넘김
      event.preventDefault();
      show(index + step);
    }
  };

  return (
    <div className="relative md:h-full">
      <div
        ref={track}
        role="group"
        aria-label={`${title} 사진`}
        tabIndex={isMany ? 0 : undefined}
        onScroll={onScroll}
        onKeyDown={onKeyDown}
        className="flex aspect-[3/2] snap-x md:absolute md:inset-0 md:aspect-auto snap-mandatory overflow-x-auto scroll-smooth [scrollbar-width:none] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary motion-reduce:scroll-auto md:rounded-card"
      >
        {photos.map(({ url }, order) => (
          <div key={url} className="size-full shrink-0 snap-center snap-always bg-surface">
            {order < loadedCount && (
              <Photo
                src={url}
                alt={`${title} 사진 ${order + 1}`}
                categoryOrder={categoryOrder}
                icon={icon}
                className="size-full"
              />
            )}
          </div>
        ))}
      </div>
      {isMany && (
        <>
          <TurnButton label="이전 사진" icon={ChevronLeft} side="left-3" disabled={index === 0} onClick={() => show(index - 1)} />
          <TurnButton
            label="다음 사진"
            icon={ChevronRight}
            side="right-3"
            disabled={index === photos.length - 1}
            onClick={() => show(index + 1)}
          />
          <p
            aria-live="polite"
            className="absolute right-3 bottom-3 rounded-pill bg-card px-3 py-1 text-label text-text shadow-floating"
          >
            {`${index + 1} / ${photos.length}`}
          </p>
        </>
      )}
    </div>
  );
}

type TurnButtonProps = { label: string; icon: LucideIcon; side: string; disabled: boolean; onClick: () => void };

/** 사진을 한 장씩 넘기는 버튼. 더 넘길 곳이 없으면 보이지 않는다 */
export function TurnButton({ label, icon: Icon, side, disabled, onClick }: TurnButtonProps) {
  return (
    <button
      type="button"
      aria-label={label}
      disabled={disabled}
      onClick={onClick}
      className={`absolute top-1/2 flex size-12 -translate-y-1/2 items-center justify-center rounded-pill bg-card text-text shadow-floating disabled:hidden ${side}`}
    >
      <Icon aria-hidden className="size-6" />
    </button>
  );
}
