import { ChevronRight } from 'lucide-react';

import { BackLink, type ParentScreen } from './BackLink';

type PageHeaderProps = {
  title: string;
  /** 제목 위의 메뉴 묶음 이름. 열 화면이 없어 누를 수 없다 */
  crumb?: string;
  /** 돌아갈 상위 화면. 두 단계 아래 화면이면 위에서부터 모두 넣는다 */
  back?: ParentScreen | ParentScreen[];
  actions?: React.ReactNode;
};

/** 호스트 센터와 관리자 콘솔의 화면 제목 (ui-design 6장) */
export function PageHeader({ title, crumb, back = [], actions }: PageHeaderProps) {
  const parents = [back].flat();
  return (
    <div className="mb-5 flex items-end justify-between gap-4">
      <div className="min-w-0">
        {(crumb || parents.length > 0) && (
          <div className="mb-1 flex items-center gap-1 text-admin-body">
            {crumb && <span className="shrink-0 text-text-muted">{crumb}</span>}
            {crumb && parents.length > 0 && (
              <ChevronRight aria-hidden className="size-4 shrink-0 text-text-muted" />
            )}
            {parents.map((parent) => (
              <BackLink key={parent.href} {...parent} />
            ))}
          </div>
        )}
        <h1 className="text-admin-display">{title}</h1>
      </div>
      {actions && <div className="flex shrink-0 gap-2">{actions}</div>}
    </div>
  );
}
