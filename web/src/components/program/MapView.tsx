'use client';

import { useEffect, useRef, useState } from 'react';

import { mapProvider } from '@/lib/map/MapProvider';

const LIMIT_MS = 10_000;

type MapViewProps = {
  roadAddress: string;
  /** 크기와 모서리 */
  className?: string;
  /** 다 그렸는지 실패했는지를 한 번 알린다 */
  onResult?: (isDrawn: boolean) => void;
};

/** 장소의 지도. 화면에 들어올 때 불러오고, 실패하거나 10초를 넘기면 자리를 없앤다 (007 research R7) */
export function MapView({ roadAddress, className = '', onResult }: MapViewProps) {
  const box = useRef<HTMLDivElement>(null);
  const report = useRef(onResult);
  const [failed, setFailed] = useState(!mapProvider.enabled);

  useEffect(() => {
    report.current = onResult;
  });

  useEffect(() => {
    const element = box.current;
    if (!element) {
      report.current?.(false);
      return;
    }
    const abort = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    const finish = (isDrawn: boolean) => {
      if (abort.signal.aborted) {
        return;
      }
      clearTimeout(timer);
      report.current?.(isDrawn);
      if (!isDrawn) {
        abort.abort();
        setFailed(true);
      }
    };
    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) {
        observer.disconnect();
        timer = setTimeout(() => finish(false), LIMIT_MS);
        mapProvider.draw(element, roadAddress, abort.signal).then(
          () => finish(true),
          () => finish(false),
        );
      }
    });
    observer.observe(element);
    return () => {
      abort.abort();
      clearTimeout(timer);
      observer.disconnect();
    };
  }, [roadAddress]);

  return failed ? null : <div ref={box} role="group" aria-label="지도" className={`bg-surface ${className}`} />;
}
