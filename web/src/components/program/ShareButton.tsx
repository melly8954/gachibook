'use client';

import { Camera, Link2, MessageCircle, Share2, type LucideIcon } from 'lucide-react';
import { useId, useRef, useState } from 'react';

import { useToast } from '@/components/feedback/Toast';
import { Button } from '@/components/ui/Button';
import { canShareToKakao, loadKakaoShare, shareToKakao } from '@/lib/share/kakaoShare';
import { useCopy } from '@/lib/share/useCopy';

const INSTAGRAM_URL = 'https://www.instagram.com/';
const COPY_FAILED = '링크를 복사하지 못했어요. 주소창의 주소를 복사해 주세요.';

type ShareButtonProps = {
  programId: number;
  title: string;
  /** 휴대폰 폭의 위쪽 바처럼 좁은 자리에서 아이콘만 보인다 */
  iconOnly?: boolean;
};

/** 프로그램 링크 공유. 휴대폰은 기기 공유 창, PC는 보낼 곳을 고르는 창을 연다 (007 C-03, research R12) */
export function ShareButton({ programId, title, iconOnly = false }: ShareButtonProps) {
  const id = useId();
  const box = useRef<HTMLDivElement>(null);
  const [open, setOpen] = useState(false);
  const toast = useToast();
  const copy = useCopy();
  const urlOf = () => `${window.location.origin}/programs/${programId}`;
  const focusButton = () => box.current?.querySelector('button')?.focus();

  const toggle = async () => {
    // Safari는 누른 버튼에 초점을 주지 않아, 바깥을 눌러도 닫히지 않게 됨
    focusButton();
    // PC의 크롬과 엣지에도 navigator.share가 있어 손가락으로 쓰는 기기인지도 봄
    if (typeof navigator.share === 'function' && window.matchMedia('(pointer: coarse)').matches) {
      try {
        await navigator.share({ title, url: urlOf() });
        return;
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') {
          return;
        }
      }
    }
    if (!open && canShareToKakao) {
      // 누르는 순간 바로 보낼 수 있게 미리 받음. 실패는 카카오톡을 누를 때 알림
      loadKakaoShare().catch(() => undefined);
    }
    setOpen(!open);
  };
  const close = () => {
    setOpen(false);
    focusButton();
  };
  const copyLink = async () => {
    if (await copy(urlOf(), '링크를 복사했어요.', COPY_FAILED)) {
      close();
    }
  };
  const openInstagram = async () => {
    // 링크를 바로 보내는 공식 기능이 없음 (007 research R12)
    if (await copy(urlOf(), '링크를 복사했어요. 인스타그램에 붙여 넣어 주세요.', COPY_FAILED)) {
      window.open(INSTAGRAM_URL, '_blank', 'noopener');
      close();
    }
  };
  const sendToKakao = async () => {
    try {
      await shareToKakao(urlOf());
      close();
    } catch {
      toast.error('카카오톡 공유를 열지 못했어요. 다시 시도하거나 링크를 복사해 주세요.');
    }
  };

  const triggerProps = { 'aria-expanded': open, 'aria-controls': id, onClick: () => void toggle() };
  return (
    <div
      ref={box}
      className="relative"
      onKeyDown={(event) => open && event.key === 'Escape' && close()}
      onBlur={(event) => !event.currentTarget.contains(event.relatedTarget) && setOpen(false)}
    >
      {iconOnly ? (
        <button
          type="button"
          aria-label="공유"
          {...triggerProps}
          className="flex size-12 items-center justify-center"
        >
          <Share2 aria-hidden className="size-6" />
        </button>
      ) : (
        <Button {...triggerProps}>
          <Share2 aria-hidden className="size-5" />
          공유
        </Button>
      )}
      {open && (
        <ul
          id={id}
          aria-label="공유할 곳"
          // 버튼이 아닌 자리를 눌러도 열린 채로 있게 함
          onMouseDown={(event) => event.preventDefault()}
          className="absolute top-full right-0 z-20 mt-1 w-52 rounded-card border border-divider bg-card p-2 shadow-floating"
        >
          {canShareToKakao && <Item icon={MessageCircle} label="카카오톡" onClick={() => void sendToKakao()} />}
          <Item icon={Camera} label="인스타그램" onClick={() => void openInstagram()} />
          <Item icon={Link2} label="링크 복사" onClick={() => void copyLink()} />
        </ul>
      )}
    </div>
  );
}

const Item = ({ icon: Icon, label, onClick }: { icon: LucideIcon; label: string; onClick: () => void }) => (
  <li>
    <button
      type="button"
      onClick={onClick}
      className="flex h-11 w-full items-center gap-3 rounded-control px-3 text-left hover:bg-surface"
    >
      <Icon aria-hidden className="size-5" />
      {label}
    </button>
  </li>
);
