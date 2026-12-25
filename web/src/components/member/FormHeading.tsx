type FormHeadingProps = { title: string; description: string; className?: string };

/** 양식 앞에서 할 일을 알리는 큰 제목과 설명. 넓은 화면에는 화면 제목이 크게 있어 설명만 보인다 (ui-design 6장) */
export function FormHeading({ title, description, className = '' }: FormHeadingProps) {
  return (
    <div className={`max-md:pb-3 ${className}`}>
      <h2 className="mb-2 text-display md:hidden">{title}</h2>
      <p className="text-text-muted">{description}</p>
    </div>
  );
}
