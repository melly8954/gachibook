import { ScreenHeader } from '@/components/layout/ScreenHeader';

type AccountPanelProps = {
  title: string;
  /** 휴대폰 폭에서 위쪽 바 없이 뒤로 가기만 둔다 */
  bare?: boolean;
  /** 휴대폰 폭에서 짧은 내용을 세로 가운데보다 조금 위에 둔다 (ui-design 6장) */
  centered?: boolean;
  children: React.ReactNode;
};

// 위아래 빈 칸의 비율이 2:3이고, 자리가 모자라면 위에서부터 스크롤됨. 24px은 본문의 아래쪽 여백
const CENTERED = {
  frame: 'max-md:flex max-md:min-h-[calc(100dvh-24px)] max-md:flex-col',
  body: "max-md:flex-1 max-md:before:flex-[2] max-md:before:content-[''] max-md:after:flex-[3] max-md:after:content-['']",
};

/** 로그인, 가입, 비밀번호 재설정 화면의 틀. 넓은 화면에서는 가운데 상자에 담는다 */
export function AccountPanel({ title, bare, centered = false, children }: AccountPanelProps) {
  return (
    <div className={`mx-auto max-w-[440px] ${centered ? CENTERED.frame : ''}`}>
      <ScreenHeader title={title} bare={bare} />
      <div
        className={`flex flex-col gap-5 md:rounded-card md:border md:border-divider md:bg-card md:p-8 ${centered ? CENTERED.body : ''}`}
      >
        {children}
      </div>
    </div>
  );
}
