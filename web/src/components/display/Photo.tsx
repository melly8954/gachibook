'use client';

import { Image as ImageIcon, type LucideIcon } from 'lucide-react';
import { useState } from 'react';

const BACKGROUNDS = [
  'bg-category-1',
  'bg-category-2',
  'bg-category-3',
  'bg-category-4',
  'bg-category-5',
  'bg-category-6',
];

type PhotoProps = {
  src: string | null | undefined;
  alt: string;
  /** 사진이 없을 때 쓸 카테고리의 표시 순서(0부터)와 아이콘 */
  categoryOrder?: number;
  icon?: LucideIcon;
  /** 크기와 모서리 */
  className?: string;
  /** 화면에 들어올 때 불러온다. 사진이 많은 목록에 쓴다 */
  lazy?: boolean;
};

/** 사진. 없거나 불러오지 못하면 카테고리 색과 아이콘의 대체 이미지를 보인다 (001 FR-014) */
export function Photo({ src, alt, categoryOrder = 0, icon: Icon = ImageIcon, className = '', lazy = false }: PhotoProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  if (!src || src === failedSrc) {
    return (
      <div
        role="img"
        aria-label={alt}
        className={`flex items-center justify-center text-text ${BACKGROUNDS[categoryOrder % BACKGROUNDS.length]} ${className}`}
      >
        <Icon aria-hidden className="size-1/4 max-h-12 min-h-5 max-w-12 min-w-5" />
      </div>
    );
  }
  return (
    // 사진 주소가 환경마다 달라(서버, 저장소) next/image의 허용 주소 설정과 변환을 쓰지 않음
    // eslint-disable-next-line @next/next/no-img-element
    <img
      ref={(image) => {
        // 화면이 살아나기 전에 이미 실패한 사진은 onError가 오지 않음
        if (image?.complete && image.naturalWidth === 0) {
          setFailedSrc(src);
        }
      }}
      src={src}
      alt={alt}
      loading={lazy ? 'lazy' : undefined}
      onError={() => setFailedSrc(src)}
      className={`object-cover ${className}`}
    />
  );
}
