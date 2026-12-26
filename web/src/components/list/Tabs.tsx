type TabsProps<T extends string> = {
  /** 화면 낭독기가 읽는 묶음 이름 */
  label: string;
  tabs: Record<T, string>;
  current: T;
  onChange: (tab: T) => void;
};

/** 화면 안 탭 (ui-design 8장) */
export function Tabs<T extends string>({ label, tabs, current, onChange }: TabsProps<T>) {
  return (
    <nav aria-label={label} className="mb-4 flex gap-6 border-b border-divider">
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
  );
}
