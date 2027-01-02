/** 구역을 세로로 쌓고 구분선으로 나누는 상자 (ui-design 8장 "구역을 나눈 화면") */
export function SplitSections({ children }: { children: React.ReactNode }) {
  return (
    <div className="divide-y divide-divider rounded-admin-card border border-divider bg-card px-6">{children}</div>
  );
}

type SplitSectionProps = { title: string; description?: string; children: React.ReactNode };

/** 왼쪽에 제목과 설명, 오른쪽에 내용을 두는 구역 */
export function SplitSection({ title, description, children }: SplitSectionProps) {
  return (
    <section aria-label={title} className="grid grid-cols-[240px_minmax(0,1fr)] gap-8 py-6">
      <div>
        <h2 className="text-admin-title">{title}</h2>
        {description && <p className="mt-1 text-admin-caption text-text-muted">{description}</p>}
      </div>
      <div className="flex min-w-0 flex-col gap-5">{children}</div>
    </section>
  );
}
