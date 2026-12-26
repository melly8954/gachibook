import { MapView } from './MapView';

type PlaceMapProps = { roadAddress: string; detailAddress: string | null };

/** 장소의 지도와 주소. 지도가 없어도 주소는 늘 보인다 (007 FR-002). 예약 상세도 함께 쓴다 */
export function PlaceMap({ roadAddress, detailAddress }: PlaceMapProps) {
  return (
    <div className="flex flex-col gap-2">
      {/* 상세 주소는 지도 업체에 보내지 않음. 지도를 없앤 뒤 주소가 바뀌면 새로 그림 */}
      <MapView
        key={roadAddress}
        roadAddress={roadAddress}
        className="isolate h-[140px] overflow-hidden rounded-control border border-divider md:h-[240px]"
      />
      <p className="break-words">{detailAddress ? `${roadAddress}, ${detailAddress}` : roadAddress}</p>
    </div>
  );
}
