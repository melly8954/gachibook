'use client';

import { LocateFixed, Minus, Plus, type LucideIcon } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';

import { isWide } from '@/lib/layout/useIsWide';
import { type DrawnMap, mapProvider } from '@/lib/map/MapProvider';

const LIMIT_MS = 10_000;

type MapViewProps = {
  roadAddress: string;
  /** 크기와 모서리 */
  className?: string;
  /**
   * 끌기와 확대·축소 버튼. `wide`는 넓은 화면에서만 켠다. 휴대폰 폭은 스크롤하다 지도가 끌리기 때문이다.
   * 스크롤과 겹치지 않는 창 안에서는 `always`를 쓴다.
   */
  controls?: 'wide' | 'always';
  /** 마커에 커서를 두거나 누르면 보일 주소 */
  label?: string;
  /** 다 그렸으면 그린 지도를, 실패했으면 null을 한 번 알린다 */
  onResult?: (map: DrawnMap | null) => void;
};

/** 장소의 지도. 화면에 들어올 때 불러오고, 실패하거나 10초를 넘기면 자리를 없앤다 (007 research R7) */
export function MapView({ roadAddress, className = '', controls, label, onResult }: MapViewProps) {
  const box = useRef<HTMLDivElement>(null);
  const report = useRef(onResult);
  const [failed, setFailed] = useState(!mapProvider.enabled);
  const [drawn, setDrawn] = useState<DrawnMap | null>(null);

  useEffect(() => {
    report.current = onResult;
  });

  useEffect(() => {
    const element = box.current;
    if (!element) {
      report.current?.(null);
      return;
    }
    const abort = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    const finish = (map: DrawnMap | null) => {
      if (abort.signal.aborted) {
        return;
      }
      clearTimeout(timer);
      report.current?.(map);
      setDrawn(map);
      if (!map) {
        abort.abort();
        setFailed(true);
      }
    };
    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) {
        observer.disconnect();
        timer = setTimeout(() => finish(null), LIMIT_MS);
        const draggable = controls === 'always' || (controls === 'wide' && isWide());
        mapProvider.draw(element, roadAddress, { draggable, label, signal: abort.signal }).then(finish, () => finish(null));
      }
    });
    observer.observe(element);
    return () => {
      abort.abort();
      clearTimeout(timer);
      observer.disconnect();
    };
  }, [roadAddress, controls, label]);

  if (failed) {
    return null;
  }
  return (
    <div role="group" aria-label="지도" className={`relative isolate bg-surface ${className}`}>
      <div ref={box} className="size-full" />
      {controls && drawn && (
        <div className={`absolute top-3 right-3 z-10 flex flex-col rounded-control bg-card text-text shadow-floating ${controls === 'wide' ? 'max-md:hidden' : ''}`}>
          <ZoomButton label="지도 확대" icon={Plus} onClick={() => drawn.zoom(1)} />
          <ZoomButton label="지도 축소" icon={Minus} onClick={() => drawn.zoom(-1)} />
          <ZoomButton label="처음 위치로" icon={LocateFixed} onClick={() => drawn.reset()} />
        </div>
      )}
    </div>
  );
}

const ZoomButton = ({ label, icon: Icon, onClick }: { label: string; icon: LucideIcon; onClick: () => void }) => (
  <button type="button" aria-label={label} title={label} onClick={onClick} className="flex size-11 items-center justify-center">
    <Icon aria-hidden className="size-5" />
  </button>
);
