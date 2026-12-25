/** 상세 화면에서 내용을 묶는 상자 */
export function Panel({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-4 rounded-admin-card border border-divider bg-card p-5">
      <h2 className="text-admin-title">{title}</h2>
      {children}
    </section>
  );
}

/** 여러 줄이거나 길 수 있는 글. 줄바꿈을 그대로 보이고, 띄어쓰기가 없어도 상자를 넘지 않는다 */
export function LongText({ children }: { children: string }) {
  return <span className="wrap-anywhere whitespace-pre-line">{children}</span>;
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
