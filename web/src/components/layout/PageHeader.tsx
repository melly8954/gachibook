type PageHeaderProps = {
  title: string;
  /** 제목 위의 메뉴 묶음이나 상위 화면 이름 */
  crumb?: string;
  actions?: React.ReactNode;
};

/** 호스트 센터와 관리자 콘솔의 화면 제목 */
export function PageHeader({ title, crumb, actions }: PageHeaderProps) {
  return (
    <div className="mb-5 flex items-end justify-between gap-4">
      <div>
        {crumb && <p className="text-admin-caption text-text-muted">{crumb}</p>}
        <h1 className="text-admin-display">{title}</h1>
      </div>
      {actions && <div className="flex gap-2">{actions}</div>}
    </div>
  );
}
