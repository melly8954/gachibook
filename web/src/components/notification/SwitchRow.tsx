'use client';

import { Switch } from '@/components/form/Switch';
import { useArea } from '@/lib/area/AreaProvider';

type SwitchRowProps = Omit<React.ComponentProps<typeof Switch>, 'label'> & { label: string; description: string };

/** 왼쪽에 이름과 설명, 오른쪽에 스위치를 두는 설정 한 줄 */
export function SwitchRow({ label, description, ...props }: SwitchRowProps) {
  const { isManage } = useArea();
  return (
    <div className={`flex items-center justify-between gap-3 ${isManage ? '' : 'min-h-14'}`}>
      <span>
        {label}
        <span className={`block text-text-muted ${isManage ? 'text-admin-caption' : 'text-caption'}`}>{description}</span>
      </span>
      <Switch label={label} {...props} />
    </div>
  );
}
