/** 상세 화면에서 내용을 묶는 상자 */
export function Panel({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-4 rounded-admin-card border border-divider bg-card p-5">
      <h2 className="text-admin-title">{title}</h2>
      {children}
    </section>
  );
}

/** 이름과 값을 나란히 보이는 목록 */
export function Facts({ items }: { items: [label: string, value: React.ReactNode][] }) {
  return (
    <dl className="grid grid-cols-[160px_1fr] gap-y-3">
      {items.map(([label, value]) => (
        <div key={label} className="contents">
          <dt className="text-text-muted">{label}</dt>
          <dd>{value}</dd>
        </div>
      ))}
    </dl>
  );
}
