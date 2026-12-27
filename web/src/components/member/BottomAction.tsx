type BottomActionProps = {
  /** 버튼이 내용 중간에 있어, 고정한 버튼에 가리지 않을 자리를 화면이 맨 아래에 따로 비운다 */
  ownSpace?: boolean;
  children: React.ReactNode;
};

/** 양식 화면의 주 버튼 자리. 휴대폰 폭에서는 화면 아래에 고정한다 (ui-design 6장) */
export function BottomAction({ ownSpace = false, children }: BottomActionProps) {
  return (
    <>
      {/* 고정한 버튼이 마지막 입력을 가리지 않게 비워 둔 자리 */}
      {!ownSpace && <div aria-hidden className="h-20 md:hidden" />}
      <div className="flex flex-col gap-2 max-md:fixed max-md:inset-x-0 max-md:bottom-0 max-md:z-20 max-md:border-t max-md:border-divider max-md:bg-background max-md:px-4 max-md:pt-3 max-md:pb-[calc(16px+env(safe-area-inset-bottom))]">
        {children}
      </div>
    </>
  );
}
