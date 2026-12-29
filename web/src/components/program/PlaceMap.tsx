'use client';

import { kakaoMapUrl } from '@gachibook/shared';
import { Copy, MapPin, Maximize2 } from 'lucide-react';
import { useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { Button, ButtonLink } from '@/components/ui/Button';
import type { DrawnMap } from '@/lib/map/MapProvider';
import { useCopy } from '@/lib/share/useCopy';

import { MapView } from './MapView';

type PlaceMapProps = { roadAddress: string; detailAddress: string | null };

/** 장소의 지도와 주소. 지도가 없어도 주소와 길찾기는 늘 보인다 (007 FR-002). 예약 상세도 함께 쓴다 */
export function PlaceMap({ roadAddress, detailAddress }: PlaceMapProps) {
  const copy = useCopy();
  const [isLarge, setIsLarge] = useState(false);
  const [drawn, setDrawn] = useState<{ roadAddress: string; map: DrawnMap | null } | null>(null);
  const address = detailAddress ? `${roadAddress}, ${detailAddress}` : roadAddress;
  const position = drawn?.roadAddress === roadAddress ? drawn.map?.position : undefined;
  return (
    <div className="flex flex-col gap-3">
      {/* 상세 주소는 지도 업체에 보내지 않음. 지도를 없앤 뒤 주소가 바뀌면 새로 그림 */}
      <MapView
        key={roadAddress}
        label={address}
        roadAddress={roadAddress}
        controls="wide"
        onResult={(map) => setDrawn({ roadAddress, map })}
        className="h-[140px] overflow-hidden rounded-control border border-divider md:h-[240px]"
      />
      <Dialog open={isLarge} title="지도" content large onEscape={() => setIsLarge(false)}>
        <p className="mt-1 mb-4 break-words text-text-muted">{address}</p>
        {isLarge && (
          <MapView
            roadAddress={roadAddress}
            label={address}
            controls="always"
            className="h-[60dvh] overflow-hidden rounded-control border border-divider"
          />
        )}
        <div className="mt-4 flex justify-end">
          <Button onClick={() => setIsLarge(false)}>닫기</Button>
        </div>
      </Dialog>
      <div className="flex flex-wrap items-center gap-x-4 gap-y-3">
        <p className="min-w-48 flex-1 break-words">{address}</p>
        <div className="flex flex-wrap gap-2">
          {position && (
            <Button onClick={() => setIsLarge(true)}>
              <Maximize2 aria-hidden className="size-5" />
              크게 보기
            </Button>
          )}
          <Button
            onClick={() =>
              void copy(address, '주소를 복사했어요.', '주소를 복사하지 못했어요. 주소를 길게 눌러 복사해 주세요.')
            }
          >
            <Copy aria-hidden className="size-5" />
            주소 복사
          </Button>
          <ButtonLink href={kakaoMapUrl(roadAddress, position)} target="_blank" rel="noopener">
            <MapPin aria-hidden className="size-5" />
            길찾기
          </ButtonLink>
        </div>
      </div>
    </div>
  );
}
