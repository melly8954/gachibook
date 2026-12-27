import { BackLink } from './BackLink';

type PageHeaderProps = {
  title: string;
  /** 제목 위의 메뉴 묶음이나 상위 화면 이름 */
  crumb?: string;
  /** 돌아갈 상위 화면. 이름이 없으면 "목록"이다 */
  back?: { href: string; label?: string };
  actions?: React.ReactNode;
};

/** 호스트 센터와 관리자 콘솔의 화면 제목 */
export function PageHeader({ title, crumb, back, actions }: PageHeaderProps) {
  return (
    <div className="mb-5 flex items-end justify-between gap-4">
      <div>
        {back && <BackLink {...back} />}
        {crumb && <p className="text-admin-caption text-text-muted">{crumb}</p>}
        <h1 className="text-admin-display">{title}</h1>
      </div>
      {actions && <div className="flex gap-2">{actions}</div>}
    </div>
  );
}
