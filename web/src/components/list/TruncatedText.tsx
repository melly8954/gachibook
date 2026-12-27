'use client';

import Link from 'next/link';
import { useCallback, useState } from 'react';

type TruncatedTextProps = { text: string; href?: string };

/**
 * 표 칸의 길이가 정해지지 않은 글. 240px을 넘으면 `...`로 줄이고, 마우스를 올리거나 초점을 두면 전체를 보인다 (ui-design 8장)
 */
export function TruncatedText({ text, href }: TruncatedTextProps) {
  const [truncated, setTruncated] = useState(false);
  const [position, setPosition] = useState<{ left: number; top: number } | null>(null);

  const measure = useCallback((element: HTMLElement | null) => {
    if (!element) {
      return;
    }
    const observer = new ResizeObserver(() => setTruncated(element.scrollWidth > element.clientWidth));
    observer.observe(element);
    return () => observer.disconnect();
  }, []);
  const show = (event: React.SyntheticEvent<HTMLElement>) => {
    const { left, bottom } = event.currentTarget.getBoundingClientRect();
    setPosition({ left, top: bottom + 4 });
  };
  const hide = () => setPosition(null);

  const props = {
    ref: measure,
    className: `block max-w-[240px] truncate ${href ? 'text-primary' : ''}`,
    onMouseEnter: show,
    onMouseLeave: hide,
    onFocus: show,
    onBlur: hide,
  };
  return (
    <>
      {href ? (
        <Link href={href} data-row-link {...props}>
          {text}
        </Link>
      ) : (
        <span tabIndex={truncated ? 0 : undefined} {...props}>
          {text}
        </span>
      )}
      {/* 표 상자가 가로로 스크롤되므로 잘리지 않게 화면 기준으로 띄움. 화면 낭독기는 줄인 칸의 전체 글을 그대로 읽음 */}
      {truncated && position && (
        <span
          aria-hidden
          data-testid="full-text"
          style={position}
          className="fixed z-30 max-w-[400px] rounded-admin-control border border-divider bg-card px-3 py-2 break-words whitespace-normal text-text shadow-floating"
        >
          {text}
        </span>
      )}
    </>
  );
}
