type DetailSectionProps = React.ComponentProps<'section'> & { title: string };

/** 손님 상세 화면의 한 구역. 넓은 화면은 왼쪽 200px에 제목을 둔다 (ui-design 8장 "상세 화면 (손님 웹)") */
export function DetailSection({ title, className = '', children, ...props }: DetailSectionProps) {
  return (
    <section
      {...props}
      className={`flex flex-col gap-3 border-t border-divider py-8 first:border-t-0 md:grid md:grid-cols-[200px_minmax(0,1fr)] md:gap-8 ${className}`}
    >
      <h2 className="text-title">{title}</h2>
      <div className="flex min-w-0 flex-col gap-4">{children}</div>
    </section>
  );
}

/** 상세 화면의 맨 위. 사진과 카드를 같은 폭으로 나란히 둔다. 사진은 정사각형으로 고정해 카드가 길어져도 커지지 않는다. 휴대폰 폭은 위아래로 쌓는다 */
export function DetailTop({ photo, children }: { photo: React.ReactNode; children: React.ReactNode }) {
  return (
    <div className="grid grid-cols-1 gap-6 md:grid-cols-2 md:gap-8">
      <div className="relative min-w-0 max-md:-mx-4 max-md:-mt-4 md:aspect-square md:self-start">{photo}</div>
      <div className="flex min-w-0 flex-col gap-5 md:rounded-card md:border md:border-divider md:bg-card md:p-6 md:shadow-card">
        {children}
      </div>
    </div>
  );
}

/** 사진 자리. 넓은 화면의 크기는 DetailTop이 정한다 */
export const DETAIL_PHOTO = 'aspect-[3/2] w-full md:absolute md:inset-0 md:aspect-auto md:h-full md:rounded-card';
