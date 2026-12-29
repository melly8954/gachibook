type TabsProps<T extends string> = {
  /** 화면 낭독기가 읽는 묶음 이름 */
  label: string;
  tabs: Record<T, string>;
  current: T;
  onChange: (tab: T) => void;
  /** 같은 줄의 오른쪽에 두는 건수나 버튼 */
  action?: React.ReactNode;
};

/** 화면 안 탭 (ui-design 8장) */
export function Tabs<T extends string>({ label, tabs, current, onChange, action }: TabsProps<T>) {
  return (
    <div className="mb-4 flex justify-between gap-3 border-b border-divider">
      <nav aria-label={label} className="flex shrink-0 gap-6">
        {(Object.entries(tabs) as [T, string][]).map(([value, name]) => (
          <button
            key={value}
            type="button"
            aria-current={value === current ? 'true' : undefined}
            onClick={() => onChange(value)}
            className="-mb-px h-10 border-b-2 border-transparent text-text-muted aria-[current]:border-primary aria-[current]:font-bold aria-[current]:text-text"
          >
            {name}
          </button>
        ))}
      </nav>
      {action}
    </div>
  );
}
