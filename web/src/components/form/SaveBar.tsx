'use client';

import { createContext, useContext, useState } from 'react';
import { createPortal } from 'react-dom';

/** `undefined`는 SaveBarArea 밖, `null`은 막대가 아직 그려지기 전이다 */
const SlotContext = createContext<HTMLElement | null | undefined>(undefined);

/** 호스트 센터와 관리자 콘솔의 본문. 아래에 저장 버튼을 고정할 막대를 둔다 (ui-design 6장) */
export function SaveBarArea({ children }: { children: React.ReactNode }) {
  const [slot, setSlot] = useState<HTMLElement | null>(null);
  return (
    <SlotContext value={slot}>
      <div className="flex-1">{children}</div>
      {/* 본문의 여백(px-8 py-6)만큼 넓혀 끝까지 채움 */}
      <div
        ref={setSlot}
        data-save-bar
        className="sticky bottom-0 z-10 -mx-8 mt-6 -mb-6 flex justify-end gap-2 border-t border-divider bg-background px-8 py-3 empty:hidden"
      />
    </SlotContext>
  );
}

/**
 * 화면의 저장 버튼 자리. 화면마다 하나만 둔다
 *
 * 버튼이 양식 밖에 그려지므로 SubmitButton을 쓰거나 `form={useFormId()}`로 양식과 이어야 한다.
 */
export function SaveBar({ children }: { children: React.ReactNode }) {
  const slot = useContext(SlotContext);
  if (slot === undefined) {
    return <div className="flex justify-end gap-2">{children}</div>;
  }
  return slot && createPortal(children, slot);
}
