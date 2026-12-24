import { ScreenHeader } from '@/components/layout/ScreenHeader';

/** 로그인, 가입, 비밀번호 재설정 화면의 틀. 넓은 화면에서는 가운데 상자에 담는다 */
export function AccountPanel({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="mx-auto max-w-[440px]">
      <ScreenHeader title={title} />
      <div className="flex flex-col gap-5 md:rounded-card md:border md:border-divider md:bg-card md:p-8">{children}</div>
    </div>
  );
}
