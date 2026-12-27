'use client';

import type { components } from '@gachibook/api-types';
import { BANNER_INTERVAL_MS, bannerAt, bannerPath, bannerSlot, stepBanner } from '@gachibook/shared';
import { ChevronLeft, ChevronRight, Pause, Play, type LucideIcon } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useEffectEvent, useLayoutEffect, useRef, useState } from 'react';

import { Photo } from '@/components/display/Photo';

type Banner = components['schemas']['PublicBanner'];

const REDUCED_MOTION = '(prefers-reduced-motion: reduce)';
/** 이 시간 동안 움직이지 않으면 스크롤이 멎은 것으로 봄 */
const SETTLE_MS = 150;

/**
 * 홈의 배너. 5초마다 저절로 넘어가고, 버튼과 키보드, 손으로도 넘긴다 (010 C-01, research R11)
 *
 * 두 장 이상이면 양 끝에 복제본을 두어 이어진 것처럼 민 뒤, 멎으면 원래 자리로 옮긴다.
 */
export function BannerCarousel({ banners }: { banners: Banner[] }) {
  const count = banners.length;
  const isMany = count > 1;
  const track = useRef<HTMLDivElement>(null);
  const settling = useRef<ReturnType<typeof setTimeout>>(undefined);
  /** 버튼이나 자동 넘김으로 가는 중인 자리. 손으로 밀면 없다 */
  const target = useRef<number | null>(null);
  const [shownId, setShownId] = useState(banners[0].id);
  // 다시 불러와 보던 배너가 없어졌으면 첫 배너
  const index = Math.max(
    banners.findIndex(({ id }) => id === shownId),
    0,
  );
  const [playing, setPlaying] = useState(() => !window.matchMedia(REDUCED_MOTION).matches);
  const [pressed, setPressed] = useState(false);
  const [hovered, setHovered] = useState(false);
  const [focused, setFocused] = useState(false);
  const [away, setAway] = useState(false);
  /** 마지막으로 바뀐 것이 직접 넘긴 것인지. 저절로 넘어간 것은 읽어 주지 않는다 */
  const [byHand, setByHand] = useState(false);
  const held = pressed || hovered || focused || away;

  const moveTo = (slot: number, behavior: ScrollBehavior) =>
    track.current?.scrollTo({ left: slot * track.current.clientWidth, behavior });

  const show = (next: number, manual: boolean) => {
    // 보이지 않게 될 링크에 초점이 있으면 잃지 않게 묶음으로 옮김
    if (track.current !== document.activeElement && track.current?.contains(document.activeElement)) {
      track.current.focus({ preventScroll: true });
    }
    setShownId(banners[next].id);
    setByHand(manual);
  };

  const turn = (step: 1 | -1, manual: boolean) => {
    const next = stepBanner(index, step, count);
    if (window.matchMedia(REDUCED_MOTION).matches) {
      target.current = bannerSlot(next);
      moveTo(target.current, 'instant');
    } else {
      if (target.current !== null && target.current !== bannerSlot(index)) {
        // 복제본으로 가던 중이면 원래 자리에서 이어감
        moveTo(bannerSlot(index), 'instant');
      }
      target.current = bannerSlot(index) + step;
      moveTo(target.current, 'smooth');
    }
    show(next, manual);
  };

  const settle = () => {
    // 누른 채 멈춘 동안에는 손 아래에서 자리를 옮기지 않음. 떼면 다시 기다린다
    if (!track.current || !isMany || pressed) {
      return;
    }
    const slot = target.current ?? Math.round(track.current.scrollLeft / track.current.clientWidth);
    const at = bannerAt(slot, count);
    target.current = null;
    if (track.current.scrollLeft !== bannerSlot(at) * track.current.clientWidth) {
      moveTo(bannerSlot(at), 'instant');
    }
    if (at !== index) {
      show(at, true);
    }
  };
  // 스크롤이 멎기를 기다리는 동안 다시 그려져도 마지막 상태로 처리
  const onSettled = useRef(settle);
  useEffect(() => {
    onSettled.current = settle;
  });
  const waitToSettle = () => {
    clearTimeout(settling.current);
    settling.current = setTimeout(() => onSettled.current(), SETTLE_MS);
  };
  const press = () => {
    target.current = null;
    clearTimeout(settling.current);
    setPressed(true);
  };
  const release = () => {
    setPressed(false);
    waitToSettle();
  };

  const place = useEffectEvent(() => {
    target.current = null;
    if (isMany) {
      moveTo(bannerSlot(index), 'instant');
    }
  });
  const ids = banners.map(({ id }) => id).join();
  // 배너가 바뀌면 같은 배너의 자리도 달라지므로 다시 맞춤
  useLayoutEffect(() => place(), [ids]);
  useEffect(() => () => clearTimeout(settling.current), []);

  const onTime = useEffectEvent(() => turn(1, false));
  useEffect(() => {
    if (!isMany || !playing || held) {
      return;
    }
    const timer = setTimeout(() => onTime(), BANNER_INTERVAL_MS);
    return () => clearTimeout(timer);
  }, [isMany, playing, held, shownId, ids]);

  useEffect(() => {
    const motion = window.matchMedia(REDUCED_MOTION);
    const onMotion = () => motion.matches && setPlaying(false);
    const onVisibility = () => setAway(document.hidden);
    motion.addEventListener('change', onMotion);
    document.addEventListener('visibilitychange', onVisibility);
    return () => {
      motion.removeEventListener('change', onMotion);
      document.removeEventListener('visibilitychange', onVisibility);
    };
  }, []);

  if (!isMany) {
    return <Slide banner={banners[0]} />;
  }

  const slots = [banners[count - 1], ...banners, banners[0]];
  return (
    <div
      // 마우스로 누른 버튼에 남은 초점은 멈추는 이유가 아님
      onFocus={(event) => setFocused(event.target.matches(':focus-visible'))}
      onBlur={(event) => !event.currentTarget.contains(event.relatedTarget) && setFocused(false)}
    >
      <div
        ref={track}
        role="group"
        aria-label="배너"
        tabIndex={0}
        onKeyDown={(event) => {
          const step = ({ ArrowLeft: -1, ArrowRight: 1 } as const)[event.key];
          if (step) {
            // 브라우저가 조금씩 스크롤하는 대신 한 장씩 넘김
            event.preventDefault();
            turn(step, true);
          }
        }}
        onScroll={waitToSettle}
        onWheel={() => (target.current = null)}
        onTouchStart={press}
        onTouchEnd={release}
        onTouchCancel={release}
        // 터치에서는 손을 뗀 뒤에도 올림이 남을 수 있어 마우스만 셈
        onPointerEnter={(event) => event.pointerType === 'mouse' && setHovered(true)}
        onPointerLeave={() => setHovered(false)}
        className="flex snap-x snap-mandatory overflow-x-auto overscroll-x-contain rounded-card [scrollbar-width:none] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
      >
        {slots.map((banner, slot) => (
          <div
            key={slot}
            // 보이지 않는 배너와 복제본에는 초점이 가지 않고 읽히지도 않음
            inert={slot !== bannerSlot(index)}
            className="w-full shrink-0 snap-center snap-always"
          >
            <Slide banner={banner} />
          </div>
        ))}
      </div>
      <div className="mt-1 flex items-center justify-end">
        <IconButton label="이전 배너" icon={ChevronLeft} onClick={() => turn(-1, true)} />
        <p aria-live={byHand ? 'polite' : 'off'} className="min-w-12 text-center text-caption text-text-muted tabular-nums">
          {`${index + 1} / ${count}`}
        </p>
        <IconButton label="다음 배너" icon={ChevronRight} onClick={() => turn(1, true)} />
        <IconButton
          label={playing ? '자동 넘김 멈춤' : '자동 넘김 재생'}
          icon={playing ? Pause : Play}
          onClick={() => setPlaying(!playing)}
        />
      </div>
    </div>
  );
}

function Slide({ banner: { imageUrl, altText, link } }: { banner: Banner }) {
  const path = bannerPath(link);
  const image = <Photo src={imageUrl} alt={altText} className="aspect-[2/1] w-full rounded-card" />;
  return path ? (
    // 묶음이 넘치는 부분을 가리므로 초점 테두리를 안쪽에 둠
    <Link href={path} draggable={false} className="block rounded-card -outline-offset-2!">
      {image}
    </Link>
  ) : (
    image
  );
}

function IconButton({ label, icon: Icon, onClick }: { label: string; icon: LucideIcon; onClick: () => void }) {
  return (
    <button
      type="button"
      aria-label={label}
      onClick={onClick}
      className="flex size-12 items-center justify-center rounded-pill text-text"
    >
      <Icon aria-hidden className="size-5" />
    </button>
  );
}
